package server

import (
	"fmt"
	"io"
	"net/http"
	"strconv"
	"strings"
)

// handleMedia serves a Civitai media path from the disk cache or the CDN.
func (s *Server) handleMedia(w http.ResponseWriter, r *http.Request) {
	path := strings.TrimPrefix(r.URL.Path, "/")
	if path == "" || strings.Contains(path, "..") || hasControlChar(path) {
		http.Error(w, "bad path", http.StatusBadRequest)
		return
	}

	parsed, ok := Parse(path)
	if !ok {
		http.NotFound(w, r)
		return
	}

	key := parsed.UUID + "/" + parsed.Variant

	if data, ok := s.disk.Get(key); ok {
		if isValidMedia(data) {
			writeMediaRange(w, r, data)
			return
		}
		// Cached file is corrupt; fall through to re-fetch and overwrite.
	}

	if data, err := s.fetchCDN(parsed.CDNURL()); err == nil && isValidMedia(data) {
		s.disk.Put(key, data)
		writeMediaRange(w, r, data)
		return
	}

	// Fallback: try the original variant once.
	if orig := parsed.OriginalURL(); orig != "" {
		if data, err := s.fetchCDN(orig); err == nil && isValidMedia(data) {
			origKey := parsed.UUID + "/original=true"
			s.disk.Put(origKey, data)
			writeMediaRange(w, r, data)
			return
		}
	}

	http.Error(w, "media not found", http.StatusBadGateway)
}

func (s *Server) fetchCDN(url string) ([]byte, error) {
	s.sem <- struct{}{}
	defer func() { <-s.sem }()

	req, err := http.NewRequest(http.MethodGet, url, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("User-Agent", s.ua)

	resp, err := s.cdn.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("cdn returned %d", resp.StatusCode)
	}
	return io.ReadAll(resp.Body)
}

// writeMediaRange serves the full body, or a byte range when the client sends
// a Range header. The cache always stores the full file; Range only slices it.
func writeMediaRange(w http.ResponseWriter, r *http.Request, data []byte) {
	w.Header().Set("Content-Type", contentType(data))
	w.Header().Set("Accept-Ranges", "bytes")
	w.Header().Set("Cache-Control", "public, max-age=31536000, immutable")

	spec := r.Header.Get("Range")
	if !strings.HasPrefix(spec, "bytes=") {
		w.WriteHeader(http.StatusOK)
		w.Write(data)
		return
	}

	parts := strings.SplitN(strings.TrimPrefix(spec, "bytes="), "-", 2)
	if len(parts) != 2 {
		w.WriteHeader(http.StatusOK)
		w.Write(data)
		return
	}

	start, errStart := strconv.ParseInt(parts[0], 10, 64)
	var end int64
	var errEnd error
	if parts[1] == "" {
		end = int64(len(data)) - 1
	} else {
		end, errEnd = strconv.ParseInt(parts[1], 10, 64)
	}

	if errStart != nil || errEnd != nil || start < 0 || end >= int64(len(data)) || start > end {
		w.Header().Set("Content-Range", fmt.Sprintf("bytes */%d", len(data)))
		w.WriteHeader(http.StatusRequestedRangeNotSatisfiable)
		return
	}

	w.Header().Set("Content-Range", fmt.Sprintf("bytes %d-%d/%d", start, end, len(data)))
	w.WriteHeader(http.StatusPartialContent)
	w.Write(data[start : end+1])
}

func contentType(b []byte) string {
	switch {
	case hasPrefix(b, 0xFF, 0xD8, 0xFF):
		return "image/jpeg"
	case hasPrefix(b, 0x89, 'P', 'N', 'G'):
		return "image/png"
	case len(b) >= 12 && string(b[0:4]) == "RIFF" && string(b[8:12]) == "WEBP":
		return "image/webp"
	case len(b) >= 12 && string(b[4:8]) == "ftyp":
		return "video/mp4"
	default:
		return "application/octet-stream"
	}
}

func hasPrefix(b []byte, vals ...byte) bool {
	if len(b) < len(vals) {
		return false
	}
	for i, v := range vals {
		if b[i] != v {
			return false
		}
	}
	return true
}

// hasControlChar reports whether s contains a control character.
func hasControlChar(s string) bool {
	for i := 0; i < len(s); i++ {
		if s[i] < 0x20 || s[i] == 0x7f {
			return true
		}
	}
	return false
}

// isValidMedia rejects empty bodies and JSON/HTML error pages.
func isValidMedia(b []byte) bool {
	if len(b) < 12 {
		return false
	}
	if b[0] == '{' || b[0] == '<' {
		return false
	}
	return contentType(b) != "application/octet-stream"
}
