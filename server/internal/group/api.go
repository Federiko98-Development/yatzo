package group

import (
	"errors"
	"log/slog"
	"net/http"
	"slices"

	"github.com/gin-gonic/gin"

	"github.com/Federiko98-Development/yatzo/server/internal/account"
	"github.com/Federiko98-Development/yatzo/server/internal/game"
	"github.com/Federiko98-Development/yatzo/server/internal/httputil"
)

const maxBody = 4 << 10

func (s *Service) Register(r gin.IRouter) {
	r = r.Group("/api/groups", httputil.LimitBody(maxBody), func(c *gin.Context) {
		if s.store == nil {
			httputil.Refuse(c, http.StatusServiceUnavailable, "accounts_unavailable")
		}
	})
	r.GET("", s.accounts.Signed(s.list))
	r.POST("", s.accounts.Signed(s.createGroup))
	r.POST("/join", s.accounts.Signed(s.joinGroup))
	r.GET("/invite/:invite", s.preview)
	r.GET("/:id", s.accounts.Signed(s.detail))
	r.GET("/:id/members/:user", s.accounts.Signed(s.card))
	r.PATCH("/:id", s.accounts.Signed(s.renameGroup))
	r.DELETE("/:id/members/:user", s.accounts.Signed(s.removeMember))
}

type person struct {
	ID     string `json:"id"`
	Name   string `json:"name"`
	Avatar int    `json:"avatar"`
	Crown  bool   `json:"crown,omitempty"`
	Me     bool   `json:"me,omitempty"`
}

func (s *Service) people(members []account.User, me string) []person {
	list := make([]person, len(members))
	for i, u := range members {
		list[i] = person{u.ID, u.Name, u.Avatar, s.accounts.IsAdmin(u), u.ID == me}
	}
	return list
}

// waiting is a lobby that the members can still enter.
type waiting struct {
	Code    string   `json:"code"`
	Players []string `json:"players"`
}

func (s *Service) waiting(c *gin.Context, id string) (*waiting, error) {
	lobbies, err := s.store.WaitingLobbies(c.Request.Context(), id)
	if err != nil {
		return nil, err
	}
	for _, l := range lobbies {
		if len(l.Players) == 0 || len(l.Players) >= game.MaxPlayers {
			continue
		}
		w := &waiting{Code: l.Code}
		for _, p := range l.Players {
			w.Players = append(w.Players, p.Name)
		}
		return w, nil
	}
	return nil, nil
}

type summary struct {
	ID      string   `json:"id"`
	Name    string   `json:"name"`
	Members []person `json:"members"`
	Lobby   *waiting `json:"lobby,omitempty"`
}

func (s *Service) list(c *gin.Context, user account.User) {
	ctx := c.Request.Context()
	groups, err := s.store.GroupsOf(ctx, user.ID)
	if err != nil {
		fail(c, err)
		return
	}
	list := make([]summary, len(groups))
	for i, g := range groups {
		members, err := s.store.Members(ctx, g.ID)
		if err != nil {
			fail(c, err)
			return
		}
		lobby, err := s.waiting(c, g.ID)
		if err != nil {
			fail(c, err)
			return
		}
		list[i] = summary{g.ID, g.Name, s.people(members, user.ID), lobby}
	}
	c.JSON(http.StatusOK, list)
}

func (s *Service) card(c *gin.Context, user account.User) {
	ctx := c.Request.Context()
	_, members, err := s.open(ctx, user.ID, c.Param("id"))
	if err == nil && !slices.ContainsFunc(members, func(m account.User) bool { return m.ID == c.Param("user") }) {
		err = ErrNotFound
	}
	if err != nil {
		fail(c, err)
		return
	}
	card, err := s.accounts.Card(ctx, c.Param("user"))
	if err != nil {
		fail(c, err)
		return
	}
	c.JSON(http.StatusOK, card)
}

type detail struct {
	summary
	Owner string   `json:"owner"` // who may rename it and remove the others
	Link  string   `json:"link"`
	QR    []string `json:"qr"`
	Stats Stats    `json:"stats"`
	// The same, apart for the two kinds of game. Only when there are both, and
	// only for who knows about the dice of the app.
	Table   *Stats `json:"table,omitempty"`
	Digital *Stats `json:"digital,omitempty"`
}

func (s *Service) detail(c *gin.Context, user account.User) {
	s.reply(c, user, c.Param("id"))
}

func (s *Service) reply(c *gin.Context, user account.User, id string) {
	ctx := c.Request.Context()
	g, members, err := s.open(ctx, user.ID, id)
	if err != nil {
		fail(c, err)
		return
	}
	users := make([]string, len(members))
	for i, m := range members {
		users[i] = m.ID
	}
	games, err := s.store.GamesTogether(ctx, users)
	if err != nil {
		fail(c, err)
		return
	}
	lobby, err := s.waiting(c, id)
	if err != nil {
		fail(c, err)
		return
	}
	link := s.publicURL + "/g/" + g.Invite
	rows, err := httputil.QR(link)
	if err != nil {
		fail(c, err)
		return
	}
	d := detail{
		summary: summary{g.ID, g.Name, s.people(members, user.ID), lobby},
		Owner:   members[0].ID, Link: link, QR: rows, Stats: stats(games, users),
	}
	if user.Dice {
		var table, digital []*game.Lobby
		for _, l := range games {
			if l.Digital {
				digital = append(digital, l)
			} else {
				table = append(table, l)
			}
		}
		if len(table) > 0 && len(digital) > 0 {
			t, d2 := stats(table, users), stats(digital, users)
			d.Table, d.Digital = &t, &d2
		}
	}
	c.JSON(http.StatusOK, d)
}

func (s *Service) createGroup(c *gin.Context, user account.User) {
	var body struct{ Name string }
	if c.ShouldBindJSON(&body) != nil {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	id, err := s.create(c.Request.Context(), user.ID, body.Name)
	if err != nil {
		fail(c, err)
		return
	}
	s.reply(c, user, id)
}

// preview is public: anyone with the link sees it before signing in.
func (s *Service) preview(c *gin.Context) {
	ctx := c.Request.Context()
	g, err := s.store.GroupByInvite(ctx, c.Param("invite"))
	if err != nil {
		fail(c, err)
		return
	}
	members, err := s.store.Members(ctx, g.ID)
	if err != nil {
		fail(c, err)
		return
	}
	type face struct {
		Name   string `json:"name"`
		Avatar int    `json:"avatar"`
	}
	faces := make([]face, len(members))
	for i, m := range members {
		faces[i] = face{m.Name, m.Avatar}
	}
	c.JSON(http.StatusOK, gin.H{"name": g.Name, "members": faces})
}

func (s *Service) joinGroup(c *gin.Context, user account.User) {
	var body struct{ Invite string }
	if c.ShouldBindJSON(&body) != nil {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	id, err := s.join(c.Request.Context(), user.ID, body.Invite)
	if err != nil {
		fail(c, err)
		return
	}
	s.reply(c, user, id)
}

func (s *Service) renameGroup(c *gin.Context, user account.User) {
	var body struct{ Name string }
	if c.ShouldBindJSON(&body) != nil {
		httputil.Refuse(c, http.StatusBadRequest, "bad_request")
		return
	}
	if err := s.rename(c.Request.Context(), user.ID, c.Param("id"), body.Name); err != nil {
		fail(c, err)
		return
	}
	s.reply(c, user, c.Param("id"))
}

func (s *Service) removeMember(c *gin.Context, user account.User) {
	if err := s.remove(c.Request.Context(), user.ID, c.Param("id"), c.Param("user")); err != nil {
		fail(c, err)
		return
	}
	c.Status(http.StatusNoContent)
}

func fail(c *gin.Context, err error) {
	var refusal Refusal
	var name game.Error
	switch {
	case errors.Is(err, ErrNotFound):
		httputil.Refuse(c, http.StatusNotFound, "not_found")
	case errors.As(err, &refusal):
		httputil.Refuse(c, http.StatusConflict, string(refusal))
	case errors.As(err, &name):
		httputil.Refuse(c, http.StatusConflict, string(name))
	default:
		slog.Error("group request", "path", c.FullPath(), "error", err)
		httputil.Refuse(c, http.StatusInternalServerError, "server_error")
	}
}
