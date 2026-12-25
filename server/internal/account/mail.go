package account

import (
	"bytes"
	"crypto/tls"
	"errors"
	"fmt"
	"log/slog"
	"mime"
	"mime/quotedprintable"
	"net"
	"net/mail"
	"net/smtp"
	"time"
)

type Mailer interface {
	Send(to, subject, text string) error
}

// LogMailer writes the messages in the log, for local development.
type LogMailer struct{}

func (LogMailer) Send(_, subject, _ string) error {
	slog.Warn("email not sent: SMTP is not configured", "subject", subject)
	return nil
}

// SMTP sends through a mail server. Security is starttls, tls or none.
type SMTP struct {
	Host, Port, User, Password, Security string
	From                                 mail.Address
}

func (m SMTP) Send(to, subject, text string) error {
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
	if _, err := w.Write(m.message(to, subject, text)); err != nil {
		return err
	}
	if err := w.Close(); err != nil {
		return err
	}
	return c.Quit()
}

func (m SMTP) message(to, subject, text string) []byte {
	var b bytes.Buffer
	for _, header := range [][2]string{
		{"From", m.From.String()},
		{"To", "<" + to + ">"},
		{"Subject", mime.QEncoding.Encode("utf-8", subject)},
		{"Date", time.Now().Format(time.RFC1123Z)},
		{"Message-ID", "<" + randomID() + "@" + m.Host + ">"},
		{"MIME-Version", "1.0"},
		{"Content-Type", "text/plain; charset=utf-8"},
		{"Content-Transfer-Encoding", "quoted-printable"},
	} {
		fmt.Fprintf(&b, "%s: %s\r\n", header[0], header[1])
	}
	b.WriteString("\r\n")
	w := quotedprintable.NewWriter(&b)
	_, _ = w.Write([]byte(text)) // a buffer never fails
	_ = w.Close()
	return b.Bytes()
}

func codeMessage(language, code string) (subject, text string) {
	if language == "en" {
		return code + " is your Yatzo code",
			"Your code to sign in to Yatzo is:\n\n" + code + "\n\nIt works once, for 10 minutes. If you did not ask for it, ignore this email.\n"
	}
	return code + " è il tuo codice Yatzo",
		"Il tuo codice per accedere a Yatzo è:\n\n" + code + "\n\nVale una volta sola, per 10 minuti. Se non l'hai chiesto tu, ignora questa email.\n"
}

func passkeyMessage(language string) (subject, text string) {
	if language == "en" {
		return "New passkey on your Yatzo account",
			"A passkey has been added to your Yatzo account.\n\nIf it was not you, sign in with a code by email and remove it from the profile.\n"
	}
	return "Nuova passkey sul tuo account Yatzo",
		"È stata aggiunta una passkey al tuo account Yatzo.\n\nSe non la riconosci, accedi con un codice via email e rimuovila dal profilo.\n"
}
