package logging

import (
	"fmt"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"
)

const dayFormat = "2006-01-02"

// Logger writes each line to the console and to a log file. The file is
// rotated daily into <path>.<date> and rotated files older than the retention
// window are removed. It is safe for concurrent use and implements io.Writer so
// it can back the standard log package.
type Logger struct {
	mu        sync.Mutex
	path      string
	file      *os.File
	day       string
	console   bool
	retention int
}

func New(path string, console bool, retentionDays int) *Logger {
	return &Logger{path: path, console: console, retention: retentionDays}
}

// Write implements io.Writer. Each call appends one timestamped line.
func (l *Logger) Write(p []byte) (int, error) {
	l.mu.Lock()
	defer l.mu.Unlock()

	line := strings.TrimRight(string(p), "\n")
	out := time.Now().Format("2006-01-02 15:04:05") + " " + line

	if l.console {
		fmt.Fprintln(os.Stdout, out)
	}
	l.openLocked()
	if l.file != nil {
		fmt.Fprintln(l.file, out)
	}
	return len(p), nil
}

// Tick rotates the file when the day changes; call it periodically.
func (l *Logger) Tick() {
	l.mu.Lock()
	defer l.mu.Unlock()
	l.openLocked()
}

func (l *Logger) Close() {
	l.mu.Lock()
	defer l.mu.Unlock()
	if l.file != nil {
		l.file.Close()
		l.file = nil
	}
}

// openLocked opens (or re-opens after rotation) the log file. The caller holds
// the mutex.
func (l *Logger) openLocked() {
	day := time.Now().Format(dayFormat)
	if l.file != nil && l.day == day {
		return
	}

	if l.file != nil {
		l.file.Close()
		l.file = nil
		if l.day != "" {
			os.Rename(l.path, fmt.Sprintf("%s.%s", l.path, l.day))
		}
	}

	if dir := filepath.Dir(l.path); dir != "" && dir != "." {
		os.MkdirAll(dir, 0o755)
	}

	f, err := os.OpenFile(l.path, os.O_APPEND|os.O_CREATE|os.O_WRONLY, 0o644)
	if err != nil {
		return
	}
	l.file = f
	l.day = day
	l.pruneLocked()
}

// pruneLocked removes rotated files older than the retention window.
func (l *Logger) pruneLocked() {
	if l.retention <= 0 {
		return
	}
	cutoff := time.Now().AddDate(0, 0, -l.retention)
	dir := filepath.Dir(l.path)
	base := filepath.Base(l.path)

	entries, err := os.ReadDir(dir)
	if err != nil {
		return
	}
	for _, e := range entries {
		if !strings.HasPrefix(e.Name(), base+".") {
			continue
		}
		info, err := e.Info()
		if err != nil {
			continue
		}
		if info.ModTime().Before(cutoff) {
			os.Remove(filepath.Join(dir, e.Name()))
		}
	}
}
