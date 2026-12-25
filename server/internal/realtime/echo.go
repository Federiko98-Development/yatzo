// Package realtime holds the WebSocket endpoints.
package realtime

import (
	"context"
	"net/http"
	"time"

	"github.com/coder/websocket"
)

const (
	maxMessage   = 4 << 10
	pingInterval = 25 * time.Second // below the usual 60 s proxy idle timeout
	writeTimeout = 10 * time.Second
)

// Echo is the phase 0 test channel: it sends back every text message.
func Echo(w http.ResponseWriter, r *http.Request) {
	// Accept rejects browser requests coming from another origin.
	conn, err := websocket.Accept(w, r, nil)
	if err != nil {
		return
	}
	defer conn.CloseNow()
	conn.SetReadLimit(maxMessage)

	ctx, cancel := context.WithCancel(r.Context())
	defer cancel()
	go keepAlive(ctx, cancel, conn)

	for {
		kind, data, err := conn.Read(ctx)
		if err != nil {
			return
		}
		if kind != websocket.MessageText {
			conn.Close(websocket.StatusUnsupportedData, "text only")
			return
		}
		writeCtx, done := context.WithTimeout(ctx, writeTimeout)
		err = conn.Write(writeCtx, websocket.MessageText, append([]byte("echo: "), data...))
		done()
		if err != nil {
			return
		}
	}
}

func keepAlive(ctx context.Context, cancel context.CancelFunc, conn *websocket.Conn) {
	ticker := time.NewTicker(pingInterval)
	defer ticker.Stop()
	for {
		select {
		case <-ctx.Done():
			return
		case <-ticker.C:
			pingCtx, done := context.WithTimeout(ctx, writeTimeout)
			err := conn.Ping(pingCtx)
			done()
			if err != nil {
				cancel()
				return
			}
		}
	}
}
