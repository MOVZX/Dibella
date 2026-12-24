package server

import (
	"compress/gzip"
	"encoding/json"
	"fmt"
	"io/fs"
	"log"
	"net/http"
	"path/filepath"
	"strings"
	"time"

	"dibella/backend/internal/cache"
	"dibella/backend/internal/civitai"
	"dibella/backend/internal/config"
)

type Server struct {
	cfg     config.Config
	civitai *civitai.Client
	disk    *cache.Disk
	db      *cache.SQLite
	cdn     *http.Client
	ua      string
	sem     chan struct{}
	start   time.Time
}

func New(cfg config.Config, civ *civitai.Client, disk *cache.Disk, db *cache.SQLite) *Server {
	cap := cfg.OutboundCap
	if cap < 1 {
		cap = 128
	}
	return &Server{
		cfg:     cfg,
		civitai: civ,
		disk:    disk,
		db:      db,
		cdn:     &http.Client{Timeout: 60 * time.Second},
		ua:      "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36",
		sem:     make(chan struct{}, cap),
		start:   time.Now(),
	}
}

// Handler routes /api/* to the JSON proxy and everything else to the media
// handler. ServeMux picks the most specific pattern, so the catch-all "/" only
// receives requests that no /api route matched. When a client API key is
// configured, every request must carry it as a Bearer token, except /healthz.
func (s *Server) Handler() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /api/v1/images", s.handleImages)
	mux.HandleFunc("GET /api/v1/model-versions/{id}", s.handleModelVersion)
	mux.HandleFunc("GET /api/v1/models/{id}", s.handleModel)
	mux.HandleFunc("GET /api/trpc/semanticImageSearch.search", s.handleSearch)
	mux.HandleFunc("GET /healthz", s.handleHealth)
	mux.HandleFunc("/", s.handleMedia)
	return s.logRequests(s.requireClientKey(mux))
}

func (s *Server) handleHealth(w http.ResponseWriter, r *http.Request) {
	files, bytes := s.cacheStats()
	imageRows, modelRows := s.db.Counts()

	resp := map[string]any{
		"status":         "ok",
		"uptime_seconds": int64(time.Since(s.start).Seconds()),
		"cache": map[string]any{
			"files": files,
			"bytes": bytes,
			"human": humanBytes(bytes),
		},
		"sqlite": map[string]any{
			"image_meta":  imageRows,
			"model_cache": modelRows,
		},
	}

	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(http.StatusOK)
	json.NewEncoder(w).Encode(resp)
}

// cacheStats counts the media files in the cache directory and sums their size.
func (s *Server) cacheStats() (int, int64) {
	var files int
	var total int64

	filepath.WalkDir(s.cfg.CacheDir, func(path string, d fs.DirEntry, err error) error {
		if err != nil || d.IsDir() {
			return nil
		}
		name := d.Name()
		if name == "meta.db" || strings.HasSuffix(name, ".tmp") {
			return nil
		}
		if info, err := d.Info(); err == nil {
			files++
			total += info.Size()
		}
		return nil
	})

	return files, total
}

func humanBytes(b int64) string {
	const unit = 1024
	if b < unit {
		return fmt.Sprintf("%d B", b)
	}
	div, exp := int64(unit), 0
	for n := b / unit; n >= unit; n /= unit {
		div *= unit
		exp++
	}
	return fmt.Sprintf("%.1f %cB", float64(b)/float64(div), "KMGTP"[exp])
}

// statusWriter records the response status code for logging.
type statusWriter struct {
	http.ResponseWriter
	status int
}

func (w *statusWriter) WriteHeader(code int) {
	w.status = code
	w.ResponseWriter.WriteHeader(code)
}

// logRequests writes one access-log line per request.
func (s *Server) logRequests(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		start := time.Now()
		rw := &statusWriter{ResponseWriter: w, status: http.StatusOK}
		next.ServeHTTP(rw, r)
		log.Printf("%s %s %d %s", r.Method, sanitizeLog(r.URL.Path), rw.status, time.Since(start).Round(time.Millisecond))
	})
}

// sanitizeLog replaces control characters so a request path cannot inject log
// lines.
func sanitizeLog(s string) string {
	b := []byte(s)
	for i, c := range b {
		if c < 0x20 || c == 0x7f {
			b[i] = '?'
		}
	}
	return string(b)
}

func (s *Server) requireClientKey(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path == "/healthz" || s.cfg.ClientAPIKey == "" {
			next.ServeHTTP(w, r)
			return
		}
		if r.Header.Get("Authorization") != "Bearer "+s.cfg.ClientAPIKey {
			http.Error(w, "unauthorized", http.StatusUnauthorized)
			return
		}
		next.ServeHTTP(w, r)
	})
}

// getUpstream fetches from Civitai under the outbound concurrency cap.
func (s *Server) getUpstream(path, query string) (int, string, []byte, error) {
	s.sem <- struct{}{}
	defer func() { <-s.sem }()
	return s.civitai.Get(path, query)
}

// proxyJSON fetches path from the upstream, rewrites media URLs in the body and
// writes the result to the client.
func (s *Server) proxyJSON(w http.ResponseWriter, r *http.Request, path, query string) {
	status, ct, body, err := s.getUpstream(path, query)
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadGateway)
		return
	}
	s.writeJSON(w, r, status, ct, RewriteMedia(body, s.cfg.PublicBase))
}

// writeJSON writes a JSON body, gzip-compressing it when the client accepts it.
func (s *Server) writeJSON(w http.ResponseWriter, r *http.Request, status int, ct string, body []byte) {
	if ct == "" {
		ct = "application/json"
	}
	w.Header().Set("Content-Type", ct)

	if len(body) > 0 && strings.Contains(strings.ToLower(r.Header.Get("Accept-Encoding")), "gzip") {
		w.Header().Set("Content-Encoding", "gzip")
		w.Header().Set("Vary", "Accept-Encoding")
		w.WriteHeader(status)
		gz := gzip.NewWriter(w)
		gz.Write(body)
		gz.Close()
		return
	}

	w.WriteHeader(status)
	w.Write(body)
}
