package main

import (
	"context"
	"log"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"dibella/backend/internal/cache"
	"dibella/backend/internal/civitai"
	"dibella/backend/internal/config"
	"dibella/backend/internal/logging"
	"dibella/backend/internal/server"
)

func main() {
	cfg := config.Load()

	logger := logging.New(cfg.LogFile, true, cfg.LogRetention)
	log.SetOutput(logger)
	log.SetFlags(0)

	done := make(chan struct{})
	go func() {
		ticker := time.NewTicker(time.Hour)
		defer ticker.Stop()
		for {
			select {
			case <-ticker.C:
				logger.Tick()
			case <-done:
				return
			}
		}
	}()

	civ := civitai.New(cfg.Upstream, cfg.APIKey)

	disk, err := cache.NewDisk(cfg.CacheDir)
	if err != nil {
		log.Fatal(err)
	}

	db, err := cache.NewSQLite(cfg.SQLitePath)
	if err != nil {
		log.Fatal(err)
	}

	srv := server.New(cfg, civ, disk, db)

	httpServer := &http.Server{Addr: ":" + cfg.Port, Handler: srv.Handler()}

	stop := make(chan os.Signal, 1)
	signal.Notify(stop, os.Interrupt, syscall.SIGTERM)

	go func() {
		log.Printf("dibella listening on :%s (upstream %s, cache %s, log %s)", cfg.Port, cfg.Upstream, cfg.CacheDir, cfg.LogFile)
		if err := httpServer.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			log.Fatal(err)
		}
	}()

	<-stop
	log.Printf("shutting down")
	close(done)

	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	if err := httpServer.Shutdown(ctx); err != nil {
		log.Printf("http shutdown: %v", err)
	}
	if err := db.Close(); err != nil {
		log.Printf("sqlite close: %v", err)
	}
	logger.Close()
	log.Printf("stopped")
}
