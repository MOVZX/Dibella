package cache

import (
	"crypto/sha256"
	"encoding/hex"
	"os"
	"path/filepath"
)

// Disk is a permanent, sharded media cache. The key is the Civitai media path
// (uuid + variant). The file lives under a shard directory named by the first
// two hex characters of its SHA-256, and the file itself is the full hash.
type Disk struct {
	root string
}

func NewDisk(root string) (*Disk, error) {
	if err := os.MkdirAll(root, 0o755); err != nil {
		return nil, err
	}
	return &Disk{root: root}, nil
}

func (d *Disk) pathFor(key string) string {
	sum := sha256.Sum256([]byte(key))
	h := hex.EncodeToString(sum[:])
	return filepath.Join(d.root, h[:2], h)
}

func (d *Disk) Get(key string) ([]byte, bool) {
	b, err := os.ReadFile(d.pathFor(key))
	if err != nil {
		return nil, false
	}
	return b, true
}

// Put writes data atomically. The file is permanent: it is only overwritten
// when the same key is stored again.
func (d *Disk) Put(key string, data []byte) error {
	p := d.pathFor(key)
	if err := os.MkdirAll(filepath.Dir(p), 0o755); err != nil {
		return err
	}
	tmp := p + ".tmp"
	if err := os.WriteFile(tmp, data, 0o644); err != nil {
		return err
	}
	return os.Rename(tmp, p)
}
