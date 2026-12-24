package logging

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

func TestWriteGoesToFile(t *testing.T) {
	path := filepath.Join(t.TempDir(), "dibella.log")
	l := New(path, false, 30)

	l.Write([]byte("hello"))
	l.Close()

	data, err := os.ReadFile(path)
	if err != nil {
		t.Fatalf("read: %v", err)
	}
	if !strings.Contains(string(data), "hello") {
		t.Fatalf("line not written, got %q", data)
	}
}

func TestRotateOnDayChange(t *testing.T) {
	dir := t.TempDir()
	path := filepath.Join(dir, "dibella.log")

	l := New(path, false, 30)
	l.Write([]byte("day one"))
	l.Close()

	// Pretend the file was opened yesterday, then write again today.
	l2 := New(path, false, 30)
	l2.day = time.Now().AddDate(0, 0, -1).Format(dayFormat)
	f, err := os.OpenFile(path, os.O_APPEND|os.O_CREATE|os.O_WRONLY, 0o644)
	if err != nil {
		t.Fatalf("open: %v", err)
	}
	l2.file = f
	l2.Write([]byte("day two"))
	l2.Close()

	entries, _ := os.ReadDir(dir)
	rotated := 0
	for _, e := range entries {
		if e.Name() != "dibella.log" {
			rotated++
		}
	}
	if rotated == 0 {
		t.Fatal("expected a rotated file after day change")
	}
}

func TestPruneOlderThanRetention(t *testing.T) {
	dir := t.TempDir()
	path := filepath.Join(dir, "dibella.log")

	old := filepath.Join(dir, "dibella.log.2020-01-01")
	if err := os.WriteFile(old, []byte("old"), 0o644); err != nil {
		t.Fatalf("write old: %v", err)
	}
	past := time.Now().AddDate(0, 0, -40)
	if err := os.Chtimes(old, past, past); err != nil {
		t.Fatalf("chtimes: %v", err)
	}

	l := New(path, false, 30)
	l.Write([]byte("x"))
	l.Close()

	if _, err := os.Stat(old); !os.IsNotExist(err) {
		t.Fatalf("old file should be pruned, err=%v", err)
	}
}
