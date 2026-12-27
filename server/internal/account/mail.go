package account

import (
	"bytes"
	"crypto/tls"
	"errors"
	"fmt"
	"log/slog"
	"mime"
	"mime/multipart"
	"mime/quotedprintable"
	"net"
	"net/mail"
	"net/smtp"
	"net/textproto"
	"strings"
	"time"
)

type Mailer interface {
	Send(to string, m Message) error
}

// Message has the same content twice, for the programs that show no HTML.
type Message struct{ Subject, Text, HTML string }

// LogMailer writes the messages in the log, for local development.
type LogMailer struct{}

func (LogMailer) Send(_ string, m Message) error {
	slog.Warn("email not sent: SMTP is not configured", "subject", m.Subject)
	return nil
}

// SMTP sends through a mail server. Security is starttls, tls or none.
type SMTP struct {
	Host, Port, User, Password, Security string
	From                                 mail.Address
}

func (m SMTP) Send(to string, message Message) error {
	addr := net.JoinHostPort(m.Host, m.Port)
	dialer := &net.Dialer{Timeout: 10 * time.Second}
	encryption := &tls.Config{ServerName: m.Host}
	var conn net.Conn
	var err error
	if m.Security == "tls" {
		conn, err = tls.DialWithDialer(dialer, "tcp", addr, encryption)
	} else {
		conn, err = dialer.Dial("tcp", addr)
	}
	if err != nil {
		return err
	}
	defer conn.Close()
	if err := conn.SetDeadline(time.Now().Add(20 * time.Second)); err != nil {
		return err
	}
	c, err := smtp.NewClient(conn, m.Host)
	if err != nil {
		return err
	}
	if m.Security == "starttls" {
		if ok, _ := c.Extension("STARTTLS"); !ok {
			return errors.New("the mail server does not offer STARTTLS")
		}
		if err := c.StartTLS(encryption); err != nil {
			return err
		}
	}
	if m.User != "" {
		if err := c.Auth(smtp.PlainAuth("", m.User, m.Password, m.Host)); err != nil {
			return err
		}
	}
	if err := c.Mail(m.From.Address); err != nil {
		return err
	}
	if err := c.Rcpt(to); err != nil {
		return err
	}
	w, err := c.Data()
	if err != nil {
		return err
	}
	if _, err := w.Write(m.encode(to, message)); err != nil {
		return err
	}
	if err := w.Close(); err != nil {
		return err
	}
	return c.Quit()
}

func (m SMTP) encode(to string, message Message) []byte {
	// The domain of the sender: another one looks forged to the spam filters.
	_, domain, _ := strings.Cut(m.From.Address, "@")
	var b bytes.Buffer
	parts := multipart.NewWriter(&b)
	for _, header := range [][2]string{
		{"From", m.From.String()},
		{"To", "<" + to + ">"},
		{"Subject", mime.QEncoding.Encode("utf-8", message.Subject)},
		{"Date", time.Now().Format(time.RFC1123Z)},
		{"Message-ID", "<" + randomID() + "@" + domain + ">"},
		{"MIME-Version", "1.0"},
		{"Content-Type", "multipart/alternative; boundary=" + parts.Boundary()},
	} {
		fmt.Fprintf(&b, "%s: %s\r\n", header[0], header[1])
	}
	b.WriteString("\r\n")
	// A buffer never fails. The last part is the one that programs prefer.
	for _, part := range [][2]string{{"text/plain", message.Text}, {"text/html", message.HTML}} {
		body, _ := parts.CreatePart(textproto.MIMEHeader{
			"Content-Type": {part[0] + "; charset=utf-8"}, "Content-Transfer-Encoding": {"quoted-printable"},
		})
		w := quotedprintable.NewWriter(body)
		_, _ = w.Write([]byte(part[1]))
		_ = w.Close()
	}
	_ = parts.Close()
	return b.Bytes()
}
