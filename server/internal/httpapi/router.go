// Package httpapi wires every HTTP route of the server.
package httpapi

import (
	"context"
	"log/slog"
	"net/http"
	"time"

	"github.com/gin-gonic/gin"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/config"
	"github.com/Federiko98-Development/yatzo/server/internal/group"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
)

// Pinger reports whether the database answers. Nil means no database.
type Pinger interface{ Ping(context.Context) error }

func New(cfg config.Config, db Pinger, lobbies *lobby.Hub, accounts *account.Service, groups *group.Service) (http.Handler, error) {
	gin.SetMode(gin.ReleaseMode)
	r := gin.New()
	// The client address comes from X-Forwarded-For only behind our own proxy.
	if err := r.SetTrustedProxies([]string{"127.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "::1/128", "fc00::/7"}); err != nil {
		return nil, err
	}
	r.Use(gin.Recovery(), logRequests, securityHeaders)

	r.GET("/healthz", func(c *gin.Context) {
		if db != nil {
			if err := db.Ping(c.Request.Context()); err != nil {
				slog.Error("health check", "error", err)
				c.JSON(http.StatusServiceUnavailable, gin.H{"status": "database unavailable", "version": cfg.Version})
				return
			}
		}
		c.JSON(http.StatusOK, gin.H{"status": "ok", "version": cfg.Version})
	})
	r.GET("/.well-known/assetlinks.json", assetLinks(cfg))
	r.GET("/api/meta", func(c *gin.Context) {
		c.JSON(http.StatusOK, gin.H{"version": cfg.Version, "minAndroidVersionCode": 1})
	})

	lobbies.Register(r, cfg.PublicURL, accounts.UserID)
	accounts.Register(r)
	groups.Register(r)

	app := webApp(cfg.WebDir)
	r.GET("/admin", adminPage(accounts, lobbies, cfg.Version, app))
	r.POST("/admin/lobbies/:code/close", closeLobby(accounts, lobbies, app))
	r.NoRoute(app)
	// Other sites cannot use the session of a browser.
	return http.NewCrossOriginProtection().Handler(r), nil
}

// assetLinks lets Android open our links in the app and share its passkeys.
func assetLinks(cfg config.Config) gin.HandlerFunc {
	links := []gin.H{}
	if len(cfg.AndroidFingerprints) > 0 {
		links = append(links, gin.H{
			"relation": []string{
				"delegate_permission/common.handle_all_urls",
				"delegate_permission/common.get_login_creds",
			},
			"target": gin.H{
				"namespace":                "android_app",
				"package_name":             cfg.AndroidPackage,
				"sha256_cert_fingerprints": cfg.AndroidFingerprints,
			},
		})
	}
	return func(c *gin.Context) { c.JSON(http.StatusOK, links) }
}

func securityHeaders(c *gin.Context) {
	h := c.Writer.Header()
	h.Set("X-Content-Type-Options", "nosniff")
	h.Set("X-Frame-Options", "DENY")
	h.Set("Referrer-Policy", "strict-origin-when-cross-origin")
	c.Next()
}

func logRequests(c *gin.Context) {
	start := time.Now()
	c.Next()
	if c.Request.URL.Path == "/healthz" && c.Writer.Status() < 400 {
		return
	}
	// The query string is left out: it can carry session identifiers.
	attrs := []any{"method", c.Request.Method, "path", c.Request.URL.Path,
		"status", c.Writer.Status(), "ms", time.Since(start).Milliseconds()}
	if len(c.Errors) > 0 {
		attrs = append(attrs, "error", c.Errors.String())
	}
	slog.Info("request", attrs...)
}
