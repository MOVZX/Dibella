package config

import (
	"log"
	"os"
	"path/filepath"
	"strconv"
	"strings"

	"github.com/BurntSushi/toml"
)

type Config struct {
	APIKey       string
	ClientAPIKey string
	Upstream     string
	Port         string
	CacheDir     string
	SQLitePath   string
	PublicBase   string
	LogFile      string
	LogRetention int
	OutboundCap  int
}

// fileConfig mirrors /etc/dibella/config.toml.
type fileConfig struct {
	APIKey       string `toml:"api_key"`
	ClientAPIKey string `toml:"client_api_key"`
	Upstream     string `toml:"upstream"`
	Port         int    `toml:"port"`
	CacheDir     string `toml:"cache_dir"`
	SQLitePath   string `toml:"sqlite_path"`
	PublicBase   string `toml:"public_base"`
	LogFile      string `toml:"log_file"`
	LogRetention int    `toml:"log_retention"`
	OutboundCap  int    `toml:"outbound_cap"`
}

const defaultConfigPath = "/etc/dibella/config.toml"

// Load reads configuration from /etc/dibella/config.toml (or DIBELLA_CONFIG),
// then applies environment overrides, then defaults. Precedence: env > file >
// default. The cache directory defaults to the deploy data dir and the SQLite
// file follows it unless overridden.
func Load() Config {
	path := os.Getenv("DIBELLA_CONFIG")
	if path == "" {
		path = defaultConfigPath
	}

	var fc fileConfig
	if _, err := os.Stat(path); err == nil {
		if _, err := toml.DecodeFile(path, &fc); err != nil {
			log.Fatalf("parse config %s: %v", path, err)
		}
		log.Printf("config loaded from %s", path)
	}

	get := func(envKey, fileVal, def string) string {
		if v := os.Getenv(envKey); v != "" {
			return v
		}
		if fileVal != "" {
			return fileVal
		}
		return def
	}

	cacheDir := get("DIBELLA_CACHE_DIR", fc.CacheDir, "/data/hdd/dibella")

	sqlitePath := get("DIBELLA_SQLITE_PATH", fc.SQLitePath, "")
	if sqlitePath == "" {
		sqlitePath = filepath.Join(cacheDir, "meta.db")
	}

	portFile := ""
	if fc.Port != 0 {
		portFile = strconv.Itoa(fc.Port)
	}

	retention := 30
	if fc.LogRetention != 0 {
		retention = fc.LogRetention
	}
	if v := os.Getenv("DIBELLA_LOG_RETENTION"); v != "" {
		if n, err := strconv.Atoi(v); err == nil {
			retention = n
		}
	}

	outboundCap := 128
	if fc.OutboundCap != 0 {
		outboundCap = fc.OutboundCap
	}
	if v := os.Getenv("DIBELLA_OUTBOUND_CAP"); v != "" {
		if n, err := strconv.Atoi(v); err == nil {
			outboundCap = n
		}
	}

	c := Config{
		APIKey:       get("CIVITAI_API_KEY", fc.APIKey, ""),
		ClientAPIKey: get("DIBELLA_CLIENT_API_KEY", fc.ClientAPIKey, ""),
		Upstream:     strings.TrimRight(get("CIVITAI_UPSTREAM", fc.Upstream, "https://civitai.red"), "/"),
		Port:         get("DIBELLA_PORT", portFile, "8080"),
		CacheDir:     cacheDir,
		SQLitePath:   sqlitePath,
		PublicBase:   strings.TrimRight(get("DIBELLA_PUBLIC_BASE", fc.PublicBase, "http://localhost:8080"), "/"),
		LogFile:      get("DIBELLA_LOG_FILE", fc.LogFile, "/var/log/dibella.log"),
		LogRetention: retention,
		OutboundCap:  outboundCap,
	}
	if c.APIKey == "" {
		log.Fatal("CIVITAI_API_KEY is required (set api_key in the config or the environment)")
	}
	return c
}
