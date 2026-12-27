package httpapi

import (
	"bytes"
	_ "embed"
	"errors"
	"html/template"
	"log/slog"
	"net/http"
	"strconv"
	"time"

	"github.com/gin-gonic/gin"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
)

//go:embed admin.html
var adminHTML string

// adminData is what the page shows.
type adminData struct {
	T                                     map[string]string
	Version                               string
	Active7, Active30, Lobbies, SoloGames int
	Players                               []account.Player
	Open                                  []lobby.Summary

	now time.Time
}

// Day tells a date, or how long ago when it is near.
func (d adminData) Day(t *time.Time) string {
	if t == nil {
		return "–"
	}
	switch daysBetween(*t, d.now) {
	case 0:
		return d.T["today"]
	case 1:
		return d.T["yesterday"]
	}
	return t.Format("02/01/2006")
}

// Ago is for the changes of a lobby, which are at most a few days old.
func (d adminData) Ago(t time.Time) string {
	switch ago := d.now.Sub(t); {
	case ago < time.Minute:
		return d.T["now"]
	case ago < time.Hour:
		return d.count(int(ago.Minutes()), "min")
	case ago < 24*time.Hour:
		return d.count(int(ago.Hours()), "h")
	default:
		return d.count(int(ago.Hours()/24), "d")
	}
}

func (d adminData) count(n int, unit string) string {
	return strconv.Itoa(n) + " " + d.T[unit]
}

func daysBetween(from, to time.Time) int {
	day := func(t time.Time) time.Time {
		y, m, d := t.UTC().Date()
		return time.Date(y, m, d, 0, 0, 0, 0, time.UTC)
	}
	return int(day(to).Sub(day(from)).Hours() / 24)
}

// adminPage is for the admins. For anyone but an admin the address is like any
// other unknown one, which opens the app.
func adminPage(accounts *account.Service, lobbies *lobby.Hub, version string, app gin.HandlerFunc) gin.HandlerFunc {
	page := template.Must(template.New("admin").Parse(adminHTML))
	return func(c *gin.Context) {
		admin, ok := accounts.Admin(c.Request)
		if !ok {
			app(c)
			return
		}
		d := adminData{T: adminTexts["it"], Version: version, now: time.Now()}
		if admin.Language == "en" {
			d.T = adminTexts["en"]
		}
		var html bytes.Buffer
		err := d.read(c, accounts, lobbies)
		if err == nil {
			err = page.Execute(&html, d)
		}
		if err != nil {
			slog.Error("admin page", "error", err)
			c.String(http.StatusInternalServerError, "server error")
			return
		}
		h := c.Writer.Header()
		h.Set("Cache-Control", "no-store")
		h.Set("X-Robots-Tag", "noindex")
		// No scripts at all: the names are written by the players.
		h.Set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; img-src 'self'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'")
		c.Data(http.StatusOK, "text/html; charset=utf-8", html.Bytes())
	}
}

// closeLobby ends a game in progress. The session cookie never comes from other sites.
func closeLobby(accounts *account.Service, lobbies *lobby.Hub, app gin.HandlerFunc) gin.HandlerFunc {
	return func(c *gin.Context) {
		if _, ok := accounts.Admin(c.Request); !ok {
			app(c)
			return
		}
		// Not found: it has just ended, and the page will show it.
		if err := lobbies.Close(c.Request.Context(), c.Param("code")); err != nil && !errors.Is(err, lobby.ErrNotFound) {
			slog.Error("close lobby", "error", err)
			c.String(http.StatusInternalServerError, "server error")
			return
		}
		c.Redirect(http.StatusSeeOther, "/admin")
	}
}

func (d *adminData) read(c *gin.Context, accounts *account.Service, lobbies *lobby.Hub) error {
	ctx := c.Request.Context()
	var err error
	if d.Players, err = accounts.Players(ctx); err != nil {
		return err
	}
	for _, p := range d.Players {
		d.SoloGames += p.SoloGames
		if p.User.LastSeen == nil {
			continue
		}
		if days := daysBetween(*p.User.LastSeen, d.now); days < 7 {
			d.Active7++
			d.Active30++
		} else if days < 30 {
			d.Active30++
		}
	}
	if d.Lobbies, err = lobbies.CountRevealed(ctx); err != nil {
		return err
	}
	d.Open, err = lobbies.Summaries(ctx)
	return err
}

//nolint:gosec // words of the page, not credentials
var adminTexts = map[string]map[string]string{
	"it": {
		"lang": "it", "title": "Admin", "app": "Torna all'app", "refresh": "Aggiorna",
		"accounts": "Iscritti", "active7": "Attivi in 7 giorni", "active30": "Attivi in 30 giorni",
		"lobbies": "Partite in lobby", "solo": "Partite da soli",
		"open": "Lobby aperte", "noOpen": "Nessuna lobby aperta.", "round": "Round", "turnOf": "tocca a",
		"waiting": "In attesa", "playing": "In corso", "finished": "Da rivelare", "spectators": "Spettatori",
		"online": "collegato", "offline": "non collegato", "close": "Chiudi partita", "closeHint": "Finisce per tutti e i punti segnati si perdono.", "closeYes": "Sì, chiudi",
		"secret":  "I punteggi restano segreti anche qui.",
		"players": "Giocatori", "noPlayers": "Nessun iscritto.", "seen": "Ultimo accesso", "since": "Iscritto il", "games": "Partite",
		"inLobby": "in lobby", "alone": "da solo", "passkeys": "Passkey", "noName": "Senza nome",
		"note":  "L'ultimo accesso è il giorno in cui la persona ha aperto l'app con il suo account. Chi gioca senza account compare solo nelle lobby.",
		"today": "Oggi", "yesterday": "Ieri", "now": "adesso", "min": "min fa", "h": "h fa", "d": "g fa",
	},
	"en": {
		"lang": "en", "title": "Admin", "app": "Back to the app", "refresh": "Refresh",
		"accounts": "Accounts", "active7": "Active in 7 days", "active30": "Active in 30 days",
		"lobbies": "Lobby games", "solo": "Solo games",
		"open": "Open lobbies", "noOpen": "No open lobbies.", "round": "Round", "turnOf": "turn of",
		"waiting": "Waiting", "playing": "Playing", "finished": "To reveal", "spectators": "Spectators",
		"online": "online", "offline": "offline", "close": "Close game", "closeHint": "It ends for everyone and the scores are lost.", "closeYes": "Yes, close it",
		"secret":  "Scores stay secret here too.",
		"players": "Players", "noPlayers": "No accounts.", "seen": "Last seen", "since": "Joined", "games": "Games",
		"inLobby": "in lobbies", "alone": "alone", "passkeys": "Passkeys", "noName": "No name",
		"note":  "Last seen is the day the person opened the app with their account. Who plays without one appears only in the lobbies.",
		"today": "Today", "yesterday": "Yesterday", "now": "now", "min": "min ago", "h": "h ago", "d": "d ago",
	},
}
