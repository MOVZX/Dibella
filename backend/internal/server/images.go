package server

import (
	"encoding/json"
	"net/http"
	"strconv"
)

// handleImages dispatches on the query: imageId means a single detail, ids
// means a batch, anything else is the feed.
func (s *Server) handleImages(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()

	switch {
	case q.Get("imageId") != "":
		s.handleImageDetail(w, r)
	case q.Get("ids") != "":
		s.handleImagesByIds(w, r)
	default:
		s.proxyJSON(w, r, "/api/v1/images", r.URL.RawQuery)
	}
}

// handleImageDetail serves one image detail, reading the metadata cache first.
func (s *Server) handleImageDetail(w http.ResponseWriter, r *http.Request) {
	id := r.URL.Query().Get("imageId")

	if body, ok := s.db.GetImageMeta(id); ok {
		s.writeJSON(w, r, http.StatusOK, "application/json", RewriteMedia([]byte(body), s.cfg.PublicBase))
		return
	}

	status, ct, body, err := s.civitai.Get("/api/v1/images", r.URL.RawQuery)
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadGateway)
		return
	}
	if status == http.StatusOK {
		s.db.PutImageMeta(id, string(body))
	}

	s.writeJSON(w, r, status, ct, RewriteMedia(body, s.cfg.PublicBase))
}

// handleImagesByIds fetches a batch, stores each item in the metadata cache and
// rewrites the response.
func (s *Server) handleImagesByIds(w http.ResponseWriter, r *http.Request) {
	status, ct, body, err := s.civitai.Get("/api/v1/images", r.URL.RawQuery)
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadGateway)
		return
	}
	if status == http.StatusOK {
		s.cacheBatchItems(body)
	}

	s.writeJSON(w, r, status, ct, RewriteMedia(body, s.cfg.PublicBase))
}

// cacheBatchItems stores each item of a batch response, wrapped back into the
// detail shape so a later single-detail request can reuse it.
func (s *Server) cacheBatchItems(body []byte) {
	var resp struct {
		Items []map[string]any `json:"items"`
	}
	if err := json.Unmarshal(body, &resp); err != nil {
		return
	}

	for _, item := range resp.Items {
		raw, ok := item["id"].(float64)
		if !ok {
			continue
		}

		id := strconv.FormatInt(int64(raw), 10)
		wrapped, err := json.Marshal(map[string]any{"items": []any{item}})
		if err != nil {
			continue
		}

		s.db.PutImageMeta(id, string(wrapped))
	}
}

// handleModelVersion and handleModel proxy model lookups and cache them.
func (s *Server) handleModelVersion(w http.ResponseWriter, r *http.Request) {
	s.proxyCachedModel(w, r, "modelVersion", "/api/v1/model-versions/")
}

func (s *Server) handleModel(w http.ResponseWriter, r *http.Request) {
	s.proxyCachedModel(w, r, "model", "/api/v1/models/")
}

func (s *Server) proxyCachedModel(w http.ResponseWriter, r *http.Request, kind, prefix string) {
	id := r.PathValue("id")
	if _, err := strconv.ParseUint(id, 10, 64); err != nil {
		http.Error(w, "invalid id", http.StatusBadRequest)
		return
	}

	if body, ok := s.db.GetModelMeta(kind, id); ok {
		s.writeJSON(w, r, http.StatusOK, "application/json", []byte(body))
		return
	}

	status, ct, body, err := s.civitai.Get(prefix+id, "")
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadGateway)
		return
	}
	if status == http.StatusOK {
		s.db.PutModelMeta(kind, id, string(body))
	}

	s.writeJSON(w, r, status, ct, body)
}

// handleSearch proxies the semantic search tRPC procedure.
func (s *Server) handleSearch(w http.ResponseWriter, r *http.Request) {
	s.proxyJSON(w, r, "/api/trpc/semanticImageSearch.search", r.URL.RawQuery)
}
