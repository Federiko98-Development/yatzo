package lobby

import (
	"context"
	"encoding/json"
	"errors"
	"log/slog"
	"net/http"
	"time"

	"github.com/coder/websocket"
	"golang.org/x/time/rate"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
)

const (
	maxMessage   = 4 << 10
	helloTimeout = 10 * time.Second
	writeTimeout = 10 * time.Second
	pingInterval = 25 * time.Second // below the usual 60 s proxy idle timeout
)

type conn struct {
	ws     *websocket.Conn
	member string
	out    chan []byte
	cancel context.CancelFunc
}

type errorMessage struct {
	Type string `json:"type"` // always "error"
	Code string `json:"code"`
}

// send never blocks: a device too slow to keep up is disconnected, and gets
// the whole state again when it comes back.
func (c *conn) send(message any) {
	data, err := json.Marshal(message)
	if err != nil {
		slog.Error("encode message", "error", err)
		return
	}
	select {
	case c.out <- data:
	default:
		c.cancel()
	}
}

func (c *conn) write(ctx context.Context) {
	ticker := time.NewTicker(pingInterval)
	defer ticker.Stop()
	defer c.cancel()
	for {
		var err error
		select {
		case <-ctx.Done():
			return
		case data := <-c.out:
			writeCtx, done := context.WithTimeout(ctx, writeTimeout)
			err = c.ws.Write(writeCtx, websocket.MessageText, data)
			done()
		case <-ticker.C:
			pingCtx, done := context.WithTimeout(ctx, writeTimeout)
			err = c.ws.Ping(pingCtx)
			done()
		}
		if err != nil {
			return
		}
	}
}

// serve runs the channel of one device. The first message carries the token,
// so that it never appears in a URL or in the logs.
func (h *Hub) serve(w http.ResponseWriter, req *http.Request, code, user string, failed func()) {
	// Accept refuses browser requests coming from another origin.
	ws, err := websocket.Accept(w, req, nil)
	if err != nil {
		return
	}
	defer ws.CloseNow()
	ws.SetReadLimit(maxMessage)
	refuse := func(code string) {
		data, _ := json.Marshal(errorMessage{"error", code})
		ctx, cancel := context.WithTimeout(req.Context(), writeTimeout)
		defer cancel()
		_ = ws.Write(ctx, websocket.MessageText, data)
		ws.Close(websocket.StatusPolicyViolation, code)
	}

	helloCtx, done := context.WithTimeout(req.Context(), helloTimeout)
	_, data, err := ws.Read(helloCtx)
	done()
	if err != nil {
		return
	}
	var hello struct{ Type, Token string }
	if json.Unmarshal(data, &hello) != nil || hello.Type != "hello" {
		refuse("bad_request")
		return
	}
	member, ok := memberID(hello.Token)
	if !ok {
		refuse("bad_request")
		return
	}
	r, err := h.acquire(req.Context(), code)
	if err != nil {
		if errors.Is(err, ErrNotFound) {
			failed()
			refuse("not_found")
		} else {
			slog.Error("load lobby", "error", err)
			refuse("server_error")
		}
		return
	}
	defer h.release(r)

	// Who signs in during a game finds it in the history too.
	if user != "" && r.claimable(user, member) {
		if err := r.change(func(l *game.Lobby) error { l.Claim(user, member); return nil }); err != nil {
			slog.Error("claim player", "error", err)
		}
	}

	ctx, cancel := context.WithCancel(req.Context())
	defer cancel()
	c := &conn{ws: ws, member: member, out: make(chan []byte, 32), cancel: cancel}
	if err := r.connect(c); err != nil {
		refuse(err.Error())
		return
	}
	defer r.disconnect(c)
	go c.write(ctx)
	r.read(ctx, c)
}

func (r *room) read(ctx context.Context, c *conn) {
	limit := rate.NewLimiter(5, 20)
	reactions := rate.NewLimiter(1, 3)
	for {
		_, data, err := c.ws.Read(ctx)
		if err != nil {
			return
		}
		if limit.Wait(ctx) != nil {
			return
		}
		var action game.Action
		if json.Unmarshal(data, &action) != nil {
			c.send(errorMessage{"error", "bad_request"})
			continue
		}
		if action.Type == "ping" {
			c.send(struct {
				Type string `json:"type"`
			}{"pong"})
			continue
		}
		if action.Type == "react" {
			if action.Reaction >= 0 && action.Reaction < game.Reactions && reactions.Allow() {
				r.react(c, action.Reaction)
			}
			continue
		}
		err = r.change(func(l *game.Lobby) error { return l.Apply(c.member, action, r.online) })
		if err != nil {
			c.send(errorMessage{"error", errorCode(err)})
		}
		if err == nil && action.Type == "leave" {
			return
		}
	}
}

// react shows a phrase to everyone who is connected now. Nothing is saved.
func (r *room) react(from *conn, reaction int) {
	r.mu.Lock()
	defer r.mu.Unlock()
	name, avatar := r.state.FirstPlayer(from.member)
	for c := range r.conns {
		c.send(struct {
			Type     string `json:"type"`
			Name     string `json:"name"`
			Avatar   int    `json:"avatar"` // -1: a spectator
			Reaction int    `json:"reaction"`
		}{"reaction", name, avatar, reaction})
	}
}

func (r *room) claimable(user, member string) bool {
	r.mu.Lock()
	defer r.mu.Unlock()
	copied, err := clone(r.state)
	return err == nil && copied.Claim(user, member)
}

func errorCode(err error) string {
	var refusal game.Error
	if errors.As(err, &refusal) {
		return string(refusal)
	}
	slog.Error("lobby action", "error", err)
	return "server_error"
}
