package httpapi

import (
	"context"
	"errors"
	"io"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"github.com/coder/websocket"

	"github.com/Federiko98-Development/yatzo/server/internal/config"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
)

type brokenDB struct{}

func (brokenDB) Ping(context.Context) error { return errors.New("down") }

func newServer(t *testing.T, db Pinger) *httptest.Server {
	t.Helper()
	dir := t.TempDir()
	for name, body := range map[string]string{
		"index.html": "<html>app</html>",
		"app.js":     "plain", "app.js.br": "brotli", "app.js.gz": "gzip",
		"0123456789abcdef0123.wasm": "wasm",
	} {
		if err := os.WriteFile(filepath.Join(dir, name), []byte(body), 0o600); err != nil {
			t.Fatal(err)
		}
	}
	h, err := New(config.Config{
		PublicURL: "http://localhost", RPID: "localhost", RPOrigins: []string{"http://localhost"},
		WebDir: dir, Version: "abc", SpikeEnabled: true,
		AndroidPackage: "it.example", AndroidFingerprints: []string{"AA:BB"},
	}, db, lobby.NewHub(lobby.NewMemoryStore()))
	if err != nil {
		t.Fatal(err)
	}
	srv := httptest.NewServer(h)
	t.Cleanup(srv.Close)
	return srv
}

func get(t *testing.T, url, encoding string) (*http.Response, string) {
	t.Helper()
	req, _ := http.NewRequest(http.MethodGet, url, nil)
	req.Header.Set("Accept-Encoding", encoding)
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatal(err)
	}
	defer res.Body.Close()
	body, err := io.ReadAll(res.Body)
	if err != nil {
		t.Fatal(err)
	}
	return res, string(body)
}

func TestHealth(t *testing.T) {
	res, body := get(t, newServer(t, nil).URL+"/healthz", "")
	if res.StatusCode != 200 || !strings.Contains(body, `"version":"abc"`) {
		t.Errorf("got %d %s", res.StatusCode, body)
	}
	if res, _ := get(t, newServer(t, brokenDB{}).URL+"/healthz", ""); res.StatusCode != 503 {
		t.Errorf("broken database: got %d, want 503", res.StatusCode)
	}
}

func TestWebApp(t *testing.T) {
	srv := newServer(t, nil)
	for _, tc := range []struct {
		path, encoding string
		status         int
		body, header   string
		value          string
	}{
		{"/", "", 200, "<html>app</html>", "Cache-Control", "no-cache"},
		{"/j/ABC234", "", 200, "<html>app</html>", "Content-Type", "text/html; charset=utf-8"},
		{"/app.js", "", 200, "plain", "Content-Encoding", ""},
		{"/app.js", "gzip, br", 200, "brotli", "Content-Encoding", "br"},
		{"/app.js", "gzip", 200, "gzip", "Content-Type", "text/javascript; charset=utf-8"},
		{"/0123456789abcdef0123.wasm", "", 200, "wasm", "Content-Type", "application/wasm"},
		{"/0123456789abcdef0123.wasm", "", 200, "wasm", "Cache-Control", "public, max-age=31536000, immutable"},
		{"/missing.js", "", 404, "", "", ""},
		{"/api/missing", "", 404, "", "", ""},
		{"/../../../../etc/passwd", "", 200, "<html>app</html>", "", ""},
	} {
		res, body := get(t, srv.URL+tc.path, tc.encoding)
		if res.StatusCode != tc.status || (tc.body != "" && body != tc.body) {
			t.Errorf("%s: got %d %q", tc.path, res.StatusCode, body)
		}
		if tc.header != "" && res.Header.Get(tc.header) != tc.value {
			t.Errorf("%s: %s = %q, want %q", tc.path, tc.header, res.Header.Get(tc.header), tc.value)
		}
	}
}

func TestAssetLinks(t *testing.T) {
	_, body := get(t, newServer(t, nil).URL+"/.well-known/assetlinks.json", "")
	for _, want := range []string{"it.example", "AA:BB", "get_login_creds", "handle_all_urls"} {
		if !strings.Contains(body, want) {
			t.Errorf("missing %q in %s", want, body)
		}
	}
}

func TestEcho(t *testing.T) {
	srv := newServer(t, nil)
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	conn, _, err := websocket.Dial(ctx, srv.URL+"/ws/echo", nil)
	if err != nil {
		t.Fatal(err)
	}
	defer conn.CloseNow()
	if err := conn.Write(ctx, websocket.MessageText, []byte("ciao")); err != nil {
		t.Fatal(err)
	}
	if _, data, err := conn.Read(ctx); err != nil || string(data) != "echo: ciao" {
		t.Errorf("got %q, %v", data, err)
	}

	_, res, err := websocket.Dial(ctx, srv.URL+"/ws/echo", &websocket.DialOptions{
		HTTPHeader: http.Header{"Origin": {"https://evil.example"}},
	})
	if err == nil || res == nil || res.StatusCode != http.StatusForbidden {
		t.Errorf("foreign origin must be refused, got %v", err)
	}
}

func TestPasskeySessions(t *testing.T) {
	srv := newServer(t, nil)
	res, err := http.Post(srv.URL+"/api/spike/passkey/register/begin", "application/json", nil)
	if err != nil || res.StatusCode != 200 {
		t.Fatalf("begin: %v %v", res, err)
	}
	res.Body.Close()
	res, err = http.Post(srv.URL+"/api/spike/passkey/login/finish?session=nope", "application/json", strings.NewReader("{}"))
	if err != nil {
		t.Fatal(err)
	}
	res.Body.Close()
	if res.StatusCode != 400 {
		t.Errorf("unknown session: got %d, want 400", res.StatusCode)
	}
}
