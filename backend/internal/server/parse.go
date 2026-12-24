package server

import (
	"strings"
)

// Parsed describes one Civitai media path. Two CDN shapes exist:
//
//	image.civitai.com/xG1nkqKTMzGDvpLrqFT7WA/<uuid>/<variant>/<filename>
//	image-b2.civitai.com/file/civitai-media-cache/<uuid>/<variant>
type Parsed struct {
	UUID     string
	Variant  string
	Filename string
	Host     string
	Path     string
}

const (
	prefixA = "xG1nkqKTMzGDvpLrqFT7WA/"
	prefixB = "file/civitai-media-cache/"
)

func Parse(path string) (Parsed, bool) {
	switch {
	case strings.HasPrefix(path, prefixB):
		rest := strings.TrimPrefix(path, prefixB)
		parts := strings.SplitN(rest, "/", 3)
		if len(parts) < 2 || parts[0] == "" || parts[1] == "" {
			return Parsed{}, false
		}
		return Parsed{UUID: parts[0], Variant: parts[1], Host: "image-b2.civitai.com", Path: path}, true

	case strings.HasPrefix(path, prefixA):
		rest := strings.TrimPrefix(path, prefixA)
		parts := strings.SplitN(rest, "/", 3)
		if len(parts) < 2 || parts[0] == "" || parts[1] == "" {
			return Parsed{}, false
		}
		filename := ""
		if len(parts) == 3 {
			filename = parts[2]
		}
		return Parsed{UUID: parts[0], Variant: parts[1], Filename: filename, Host: "image.civitai.com", Path: path}, true
	}

	return Parsed{}, false
}

func (p Parsed) CDNURL() string {
	return "https://" + p.Host + "/" + p.Path
}

// OriginalURL rebuilds the path with the original=true variant, used as a
// fallback when the requested variant fails.
func (p Parsed) OriginalURL() string {
	if p.Host != "image.civitai.com" {
		return ""
	}
	filename := p.Filename
	if filename == "" {
		filename = p.UUID + ".jpg"
	}
	return "https://" + p.Host + "/" + prefixA + p.UUID + "/original=true/" + filename
}
