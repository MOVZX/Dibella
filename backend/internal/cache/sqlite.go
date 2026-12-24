package cache

import (
	"database/sql"
	"time"

	_ "modernc.org/sqlite"
)

// SQLite stores cached metadata. image_meta keeps the detail response body per
// image id; model_cache keeps model and model-version bodies. Bodies are stored
// raw because Civitai meta is free-form.
type SQLite struct {
	db *sql.DB
}

func NewSQLite(path string) (*SQLite, error) {
	db, err := sql.Open("sqlite", path)
	if err != nil {
		return nil, err
	}

	schema := `
	CREATE TABLE IF NOT EXISTS image_meta (
		imageId TEXT PRIMARY KEY,
		body TEXT NOT NULL,
		fetchedAt INTEGER NOT NULL
	);
	CREATE TABLE IF NOT EXISTS model_cache (
		id TEXT NOT NULL,
		kind TEXT NOT NULL,
		body TEXT NOT NULL,
		fetchedAt INTEGER NOT NULL,
		PRIMARY KEY (id, kind)
	);`

	if _, err := db.Exec(schema); err != nil {
		return nil, err
	}

	return &SQLite{db: db}, nil
}

func (s *SQLite) GetImageMeta(imageId string) (string, bool) {
	var body string
	err := s.db.QueryRow(`SELECT body FROM image_meta WHERE imageId = ?`, imageId).Scan(&body)
	if err != nil {
		return "", false
	}
	return body, true
}

func (s *SQLite) PutImageMeta(imageId, body string) {
	s.db.Exec(
		`INSERT INTO image_meta (imageId, body, fetchedAt) VALUES (?, ?, ?)
		 ON CONFLICT(imageId) DO UPDATE SET body = excluded.body, fetchedAt = excluded.fetchedAt`,
		imageId, body, time.Now().Unix(),
	)
}

func (s *SQLite) GetModelMeta(kind, id string) (string, bool) {
	var body string
	err := s.db.QueryRow(`SELECT body FROM model_cache WHERE kind = ? AND id = ?`, kind, id).Scan(&body)
	if err != nil {
		return "", false
	}
	return body, true
}

func (s *SQLite) PutModelMeta(kind, id, body string) {
	s.db.Exec(
		`INSERT INTO model_cache (id, kind, body, fetchedAt) VALUES (?, ?, ?, ?)
		 ON CONFLICT(id, kind) DO UPDATE SET body = excluded.body, fetchedAt = excluded.fetchedAt`,
		id, kind, body, time.Now().Unix(),
	)
}

// Close flushes and closes the database.
func (s *SQLite) Close() error {
	return s.db.Close()
}

// Counts returns the row counts of the metadata tables.
func (s *SQLite) Counts() (int, int) {
	var imageRows, modelRows int
	s.db.QueryRow(`SELECT COUNT(*) FROM image_meta`).Scan(&imageRows)
	s.db.QueryRow(`SELECT COUNT(*) FROM model_cache`).Scan(&modelRows)
	return imageRows, modelRows
}
