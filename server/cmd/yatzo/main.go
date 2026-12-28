package main

import (
	"context"
	"errors"
	"flag"
	"fmt"
	"log/slog"
	"net"
	"net/http"
	"os"
	"os/signal"
	"strings"
	"syscall"
	"time"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/config"
	"github.com/Federiko98-Development/yatzo/server/internal/group"
	"github.com/Federiko98-Development/yatzo/server/internal/httpapi"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/store"
)

// version is set at build time with -ldflags "-X main.version=...".
var version = "dev"

func main() {
	healthcheck := flag.Bool("healthcheck", false, "check the running server and exit")
	flag.Parse()
	run := serve
	if *healthcheck {
		run = checkHealth
	}
	if err := run(); err != nil {
		slog.Error("fatal", "error", err)
		os.Exit(1)
	}
}

func serve() error {
	cfg, err := config.Load(version)
	if err != nil {
		return err
	}
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	var db httpapi.Pinger
	var users account.Store
	var groups group.Store
	var lobbies lobby.Store = lobby.NewMemoryStore()
	if cfg.DatabaseURL != "" {
		s, err := store.Open(ctx, cfg.DatabaseURL)
		if err != nil {
			return err
		}
		defer s.Close()
		db, lobbies, users, groups = s, s, s, s
	} else {
		slog.Warn("YATZO_DATABASE_URL is empty: running without a database")
	}

	hub := lobby.NewHub(lobbies)
	go hub.CleanUp(ctx)
	accounts, err := account.New(account.Options{
		RPID: cfg.RPID, RPOrigins: cfg.RPOrigins, Secure: strings.HasPrefix(cfg.PublicURL, "https:"),
		Admins: cfg.AdminEmails,
	}, users, mailer(cfg), hub)
	if err != nil {
		return err
	}
	go accounts.CleanUp(ctx)
	handler, err := httpapi.New(cfg, db, hub, accounts, group.New(groups, accounts, hub, cfg.PublicURL))
	if err != nil {
		return err
	}
	srv := &http.Server{
		Addr: cfg.Addr, Handler: handler,
		ReadHeaderTimeout: 10 * time.Second, IdleTimeout: 2 * time.Minute,
	}
	failed := make(chan error, 1)
	go func() { failed <- srv.ListenAndServe() }()
	slog.Info("listening", "addr", cfg.Addr, "version", version, "url", cfg.PublicURL)

	select {
	case err := <-failed:
		return err
	case <-ctx.Done():
	}
	shutdown, cancel := context.WithTimeout(context.Background(), 8*time.Second)
	defer cancel()
	if err := srv.Shutdown(shutdown); err != nil && !errors.Is(err, context.DeadlineExceeded) {
		return err
	}
	return nil
}

// mailer is nil when no email can be sent: the app then says that accounts are off.
func mailer(cfg config.Config) account.Mailer {
	switch {
	case cfg.SMTPHost != "":
		return account.SMTP{Host: cfg.SMTPHost, Port: cfg.SMTPPort, User: cfg.SMTPUser, Password: cfg.SMTPPassword, Security: cfg.SMTPSecurity, From: cfg.SMTPFrom}
	case cfg.RPID == "localhost":
		return account.LogMailer{}
	}
	slog.Warn("YATZO_SMTP_HOST is empty: nobody can sign in by email")
	return nil
}

// checkHealth backs the container health check: the image has no curl.
func checkHealth() error {
	cfg, err := config.Load(version)
	if err != nil {
		return err
	}
	_, port, err := net.SplitHostPort(cfg.Addr)
	if err != nil {
		return err
	}
	client := http.Client{Timeout: 4 * time.Second}
	res, err := client.Get("http://127.0.0.1:" + port + "/healthz")
	if err != nil {
		return err
	}
	defer res.Body.Close()
	if res.StatusCode != http.StatusOK {
		return fmt.Errorf("unhealthy: %s", res.Status)
	}
	return nil
}
