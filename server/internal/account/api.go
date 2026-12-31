package account

import (
	"errors"
	"log/slog"
	"net/http"
	"net/mail"
	"slices"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"golang.org/x/time/rate"

	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/httputil"
	"github.com/Federiko98-Development/yatzo/server/internal/lobby"
	"github.com/Federiko98-Development/yatzo/server/internal/rules"
)

const (
	maxBody   = 64 << 10
	maxImport = 40 // games in one request: the app sends more requests
)

func (s *Service) Register(r gin.IRouter) {
	history := r.Group("/api/games")
	history.GET("", s.games)
	history.GET("/:code", s.gameDetail)

	r = r.Group("", httputil.LimitBody(maxBody), func(c *gin.Context) {
		if s.store == nil {
			httputil.Refuse(c, http.StatusServiceUnavailable, "accounts_unavailable")
		}
	})
	attempts := httputil.NewLimits(rate.Every(5*time.Second), 20)
	limited := func(c *gin.Context) {
		if !attempts.Of(c.ClientIP()).Allow() {
			httputil.Refuse(c, http.StatusTooManyRequests, "too_many_requests")
		}
	}
	r.POST("/api/auth/code", limited, s.sendCode())
	r.POST("/api/auth/verify", limited, s.verify)
	r.POST("/api/auth/passkey/login/begin", limited, s.loginBegin)
	r.POST("/api/auth/passkey/login/finish", limited, s.loginFinish)
	r.POST("/api/auth/passkey/register/begin", s.Signed(s.registerBegin))
	r.POST("/api/auth/passkey/register/finish", s.Signed(s.registerFinish))
	r.DELETE("/api/auth/passkeys/:id", s.Signed(s.deletePasskey))
	r.POST("/api/auth/logout", s.logout)

	r.GET("/api/me", s.Signed(s.me))
	r.PATCH("/api/me", s.Signed(s.updateMe))
	r.DELETE("/api/me", s.Signed(s.deleteMe))
	r.POST("/api/games/import", s.Signed(s.importGames))
}

// Signed passes the user of the session to the handler.
func (s *Service) Signed(handle func(*gin.Context, User)) gin.HandlerFunc {
	return func(c *gin.Context) {
		id := s.UserID(c.Request)
		if id == "" {
			httputil.Refuse(c, http.StatusUnauthorized, "signed_out")
			return
		}
		user, err := s.store.User(c.Request.Context(), id)
		if err != nil {
			fail(c, err)
			return
		}
		handle(c, user)
	}
}

// sendCode answers the same whether the address has an account or not.
func (s *Service) sendCode() gin.HandlerFunc {
	perEmail := httputil.NewLimits(rate.Every(10*time.Minute), 3)
	everyone := rate.NewLimiter(rate.Every(5*time.Second), 30) // protects the mail server
	return func(c *gin.Context) {
		var body struct{ Email, Language string }
		if c.ShouldBindJSON(&body) != nil {
			httputil.Refuse(c, http.StatusBadRequest, "bad_request")
			return
		}
		email, ok := cleanEmail(body.Email)
		if !ok {
			httputil.Refuse(c, http.StatusBadRequest, "invalid_email")
			return
		}
		if s.mail == nil {
			httputil.Refuse(c, http.StatusServiceUnavailable, "accounts_unavailable")
			return
		}
		if !perEmail.Of(email).Allow() || !everyone.Allow() {
			httputil.Refuse(c, http.StatusTooManyRequests, "too_many_requests")
			return
		}
		if err := s.mail.Send(email, codeMessage(body.Language, s.codes.issue(email))); err != nil {
			slog.Error("send code", "error", err)
			httputil.Refuse(c, http.StatusBadGateway, "email_failed")
			return
		}
		c.Status(http.StatusNoContent)
	}
}

func cleanEmail(raw string) (string, bool) {
	raw = strings.ToLower(strings.TrimSpace(raw))
	address, err := mail.ParseAddress(raw)
	if err != nil || address.Address != raw || len(raw) > 254 {
		return "", false
	}
	_, domain, _ := strings.Cut(raw, "@")
	return raw, strings.Contains(domain, ".")
}

func (s *Service) verify(c *gin.Context) {
	var body struct{ Email, Code, Language string }
	if c.ShouldBindJSON(&body) != nil {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	email, _ := cleanEmail(body.Email)
	if !s.codes.use(email, strings.TrimSpace(body.Code)) {
		httputil.Refuse(c, http.StatusUnauthorized, "wrong_code")
		return
	}
	language := "it"
	if body.Language == "en" {
		language = "en"
	}
	user, err := s.store.UserByEmail(c.Request.Context(), email, language)
	if err != nil {
		fail(c, err)
		return
	}
	s.signIn(c, user)
}

func (s *Service) signIn(c *gin.Context, user User) {
	token := randomID()
	if err := s.store.CreateSession(c.Request.Context(), hash(token), user.ID, time.Now().Add(sessionTTL)); err != nil {
		fail(c, err)
		return
	}
	s.seen(c.Request.Context(), user.ID)
	s.setCookie(c, token, int(sessionTTL.Seconds()))
	s.replyMe(c, user)
}

func (s *Service) setCookie(c *gin.Context, token string, maxAge int) {
	c.SetSameSite(http.SameSiteStrictMode)
	c.SetCookie(cookieName, token, maxAge, "/", "", s.secure, true)
}

func (s *Service) logout(c *gin.Context) {
	if hash, ok := sessionHash(c.Request); ok {
		if err := s.store.DeleteSession(c.Request.Context(), hash); err != nil {
			fail(c, err)
			return
		}
	}
	s.setCookie(c, "", -1)
	c.Status(http.StatusNoContent)
}

func (s *Service) replyMe(c *gin.Context, user User) {
	passkeys, err := s.store.Passkeys(c.Request.Context(), user.ID)
	if err != nil {
		fail(c, err)
		return
	}
	streak, err := s.lobbies.Streak(c.Request.Context(), user.ID)
	if err != nil {
		fail(c, err)
		return
	}
	// Once won, a prize stays: later games cannot take it away.
	prizes, err := s.lobbies.Prizes(c.Request.Context(), user.ID)
	if err == nil && user.DiceSets|prizes != user.DiceSets {
		user.DiceSets |= prizes
		err = s.store.SaveUser(c.Request.Context(), user)
	}
	if err != nil {
		fail(c, err)
		return
	}
	medals, won, err := s.lobbies.MedalsOf(c.Request.Context(), user.ID)
	if err != nil {
		fail(c, err)
		return
	}
	shown := ""
	if held := won.Shown(user.Medal); held != nil {
		shown = held.Kind
	}
	list := make([]gin.H, len(passkeys))
	for i, p := range passkeys {
		list[i] = gin.H{"id": p.ID, "createdAt": p.CreatedAt.UnixMilli()}
	}
	user = s.unlocked(user)
	c.JSON(http.StatusOK, gin.H{
		"email": user.Email, "name": user.Name, "avatar": user.Avatar,
		"dice": user.Dice, "golden": user.Golden, "premium": user.Premium, "diceSets": user.DiceSets, "passkeys": list,
		"admin": s.admin(user), "streak": streak, "medals": medals, "medal": shown,
	})
}

// me also keeps alive the session of who uses the app, which asks at every start.
func (s *Service) me(c *gin.Context, user User) {
	s.seen(c.Request.Context(), user.ID)
	hash, _ := sessionHash(c.Request)
	_, expires, err := s.store.Session(c.Request.Context(), hash)
	if err == nil && time.Until(expires) < sessionTTL-24*time.Hour {
		if err = s.store.ExtendSession(c.Request.Context(), hash, time.Now().Add(sessionTTL)); err == nil {
			cookie, _ := c.Request.Cookie(cookieName)
			s.setCookie(c, cookie.Value, int(sessionTTL.Seconds()))
		}
	}
	if err != nil {
		slog.Error("extend session", "error", err)
	}
	s.replyMe(c, user)
}

func (s *Service) updateMe(c *gin.Context, user User) {
	var body struct {
		Name     *string `json:"name"`
		Avatar   *int    `json:"avatar"`
		Language string  `json:"language"`
		Dice     bool    `json:"dice"` // once found, the secrets stay
		Golden   bool    `json:"golden"`
		Premium  bool    `json:"premium"`
		DiceSets int     `json:"diceSets"`
		Medal    *string `json:"medal"`
	}
	if c.ShouldBindJSON(&body) != nil {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	if body.Name != nil {
		name, err := game.CleanName(*body.Name)
		if err != nil {
			httputil.Refuse(c, http.StatusConflict, err.Error())
			return
		}
		user.Name = name
	}
	user.Golden = user.Golden || body.Golden
	user.Premium = user.Premium || body.Premium
	user.DiceSets |= body.DiceSets & game.FoundInApp
	user.Dice = user.Dice || body.Dice || user.Golden
	if body.Avatar != nil && *body.Avatar != user.Avatar {
		has := s.unlocked(user)
		if !game.MayWear(*body.Avatar, has.DiceSets) || (*body.Avatar == game.GoldenAvatar && !has.Golden) {
			httputil.Refuse(c, http.StatusBadRequest, "bad_request")
			return
		}
		user.Avatar = *body.Avatar
	}
	if body.Language == "it" || body.Language == "en" {
		user.Language = body.Language
	}
	if body.Medal != nil {
		if len(user.Medals[*body.Medal]) == 0 {
			httputil.Refuse(c, http.StatusBadRequest, "bad_request")
			return
		}
		user.Medal = *body.Medal
	}
	if err := s.store.SaveUser(c.Request.Context(), user); err != nil {
		fail(c, err)
		return
	}
	s.replyMe(c, user)
}

// deleteMe also takes the name out of the games that others can still read.
func (s *Service) deleteMe(c *gin.Context, user User) {
	if err := s.lobbies.Forget(c.Request.Context(), user.ID); err != nil {
		fail(c, err)
		return
	}
	if err := s.store.DeleteUser(c.Request.Context(), user.ID); err != nil {
		fail(c, err)
		return
	}
	s.setCookie(c, "", -1)
	c.Status(http.StatusNoContent)
}

func (s *Service) deletePasskey(c *gin.Context, user User) {
	if err := s.store.DeletePasskey(c.Request.Context(), user.ID, c.Param("id")); err != nil {
		fail(c, err)
		return
	}
	s.replyMe(c, user)
}

// importGames adds solo games, and the lobby games played on this device
// before signing in. Sending a game again changes nothing.
func (s *Service) importGames(c *gin.Context, user User) {
	var body struct {
		Games  []SoloGame `json:"games"`
		Device bool       `json:"device"`
	}
	if c.ShouldBindJSON(&body) != nil || len(body.Games) > maxImport {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	for i := range body.Games {
		g := &body.Games[i]
		if g.FinishedAt <= 0 || !playable(g.Sheet) {
			httputil.Refuse(c, http.StatusBadRequest, "invalid_score")
			return
		}
		g.UserID = user.ID
	}
	if err := s.store.SaveSoloGames(c.Request.Context(), body.Games); err != nil {
		fail(c, err)
		return
	}
	if member, ok := lobby.Device(c); ok && body.Device {
		if err := s.lobbies.Claim(c.Request.Context(), user.ID, member); err != nil {
			fail(c, err)
			return
		}
	}
	c.Status(http.StatusNoContent)
}

// playable replays a game to check that the rules allow it.
func playable(sheet Sheet) bool {
	var replayed rules.Sheet
	for _, move := range sheet.Moves {
		var err error
		if replayed, err = replayed.Play(sheet.Options, move); err != nil {
			return false
		}
	}
	return replayed.Complete()
}

type playedGame struct {
	Code       string   `json:"code,omitempty"` // empty for solo games
	FinishedAt int64    `json:"finishedAt"`
	Sheet      Sheet    `json:"sheet"` // of who asks
	Results    []result `json:"results,omitempty"`
	Quitters   []result `json:"quitters,omitempty"` // who abandoned it, out of the ranking
	Digital    bool     `json:"digital,omitempty"`
}

type result struct {
	Name   string `json:"name"`
	Avatar int    `json:"avatar"`
	Total  int    `json:"total"`
	Me     bool   `json:"me"`
	Crown  bool   `json:"crown,omitempty"`
}

// games lists the finished games of the account, or of the device of a guest.
func (s *Service) games(c *gin.Context) {
	member, ok := lobby.Device(c)
	if !ok {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	ctx, user := c.Request.Context(), s.UserID(c.Request)
	list := []playedGame{}
	lobbies, err := s.lobbies.Played(ctx, user, member)
	if err != nil {
		fail(c, err)
		return
	}
	for _, l := range lobbies {
		me := l.PlayerOf(user, member)
		g := playedGame{Code: l.Code, Digital: l.Digital, FinishedAt: l.EndedAt().UnixMilli(), Sheet: Sheet{l.Options, me.Sheet}}
		for _, p := range l.Players {
			r := result{p.Name, p.Avatar, p.Sheet.Score(l.Options).Total, p.ID == me.ID, p.Crown}
			switch {
			case !p.Removed:
				g.Results = append(g.Results, r)
			case p.Quit:
				g.Quitters = append(g.Quitters, r)
			}
		}
		list = append(list, g)
	}
	if user != "" {
		solo, err := s.store.SoloGames(ctx, user)
		if err != nil {
			fail(c, err)
			return
		}
		for _, g := range solo {
			list = append(list, playedGame{FinishedAt: g.FinishedAt, Sheet: g.Sheet})
		}
	}
	slices.SortFunc(list, func(a, b playedGame) int { return int(b.FinishedAt - a.FinishedAt) })
	c.JSON(http.StatusOK, list)
}

// gameDetail gives everyone's sheets of a finished lobby, to who played in it.
func (s *Service) gameDetail(c *gin.Context) {
	member, ok := lobby.Device(c)
	if !ok {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	view, err := s.lobbies.Result(c.Request.Context(), c.Param("code"), s.UserID(c.Request), member)
	if errors.Is(err, lobby.ErrNotFound) {
		httputil.Refuse(c, http.StatusNotFound, "not_found")
		return
	}
	if err != nil {
		fail(c, err)
		return
	}
	c.JSON(http.StatusOK, view)
}

func fail(c *gin.Context, err error) {
	if errors.Is(err, ErrNotFound) {
		httputil.Refuse(c, http.StatusNotFound, "not_found")
		return
	}
	slog.Error("account request", "path", c.FullPath(), "error", err)
	httputil.Refuse(c, http.StatusInternalServerError, "server_error")
}
