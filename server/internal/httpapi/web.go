package httpapi

import (
	"mime"
	"net/http"
	"os"
	"path"
	"path/filepath"
	"regexp"
	"strings"

	"github.com/gin-gonic/gin"
)

func init() {
	// The runtime image has no system MIME table; browsers refuse to stream
	// WebAssembly served with any other type.
	for ext, kind := range map[string]string{
		".wasm": "application/wasm", ".js": "text/javascript; charset=utf-8",
		".mjs": "text/javascript; charset=utf-8", ".webmanifest": "application/manifest+json",
		".ttf": "font/ttf", ".cvr": "application/octet-stream",
	} {
		_ = mime.AddExtensionType(ext, kind)
	}
}

// Bundler output such as 1a2b3c4d5e6f7a8b9c0d.wasm never changes content.
var hashedName = regexp.MustCompile(`(^|[.-])[0-9a-f]{16,}\.`)

// webApp serves the compiled client, falling back to index.html so that links
// such as /j/ABC234 open the app.
func webApp(dir string) gin.HandlerFunc {
	return func(c *gin.Context) {
		if c.Request.Method != http.MethodGet && c.Request.Method != http.MethodHead {
			c.JSON(http.StatusNotFound, gin.H{"error": "not found"})
			return
		}
		// Clean on a rooted path cannot escape dir.
		name := path.Clean("/" + c.Request.URL.Path)
		if strings.HasPrefix(name, "/api/") || strings.HasPrefix(name, "/ws/") {
			c.JSON(http.StatusNotFound, gin.H{"error": "not found"})
			return
		}
		file := filepath.Join(dir, filepath.FromSlash(name))
		if !isFile(file) {
			if path.Ext(name) != "" {
				c.JSON(http.StatusNotFound, gin.H{"error": "not found"})
				return
			}
			name, file = "/index.html", filepath.Join(dir, "index.html")
			if !isFile(file) {
				c.String(http.StatusNotFound, "web client not built")
				return
			}
		}

		h := c.Writer.Header()
		if hashedName.MatchString(path.Base(name)) {
			h.Set("Cache-Control", "public, max-age=31536000, immutable")
		} else {
			h.Set("Cache-Control", "no-cache")
		}
		if kind := mime.TypeByExtension(path.Ext(name)); kind != "" {
			h.Set("Content-Type", kind)
		}
		h.Add("Vary", "Accept-Encoding")
		accepted := c.GetHeader("Accept-Encoding")
		for _, enc := range []struct{ token, ext string }{{"br", ".br"}, {"gzip", ".gz"}} {
			if strings.Contains(accepted, enc.token) && isFile(file+enc.ext) {
				h.Set("Content-Encoding", enc.token)
				file += enc.ext
				break
			}
		}
		serveFile(c, file)
	}
}

// serveFile avoids http.ServeFile, which redirects /index.html to /.
func serveFile(c *gin.Context, file string) {
	f, err := os.Open(file) //nolint:gosec // webApp cleans the path
	if err != nil {
		c.Status(http.StatusNotFound)
		return
	}
	defer f.Close()
	info, err := f.Stat()
	if err != nil {
		c.Status(http.StatusInternalServerError)
		return
	}
	http.ServeContent(c.Writer, c.Request, "", info.ModTime(), f)
}

func isFile(p string) bool {
	info, err := os.Stat(p)
	return err == nil && info.Mode().IsRegular()
}
