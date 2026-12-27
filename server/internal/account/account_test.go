package account

import (
	"bufio"
	"bytes"
	"io"
	"mime"
	"mime/multipart"
	"net"
	"net/mail"
	"strings"
	"testing"
	"time"
)

func TestCodes(t *testing.T) {
	var c codes
	code := c.issue("a@b.it")
	if c.use("x@b.it", code) || !c.use("a@b.it", code) || c.use("a@b.it", code) {
		t.Error("a code works once, for its address")
	}
	code = c.issue("a@b.it")
	for range codeAttempts {
		if c.use("a@b.it", "wrong") {
			t.Fatal("wrong code accepted")
		}
	}
	if c.use("a@b.it", code) {
		t.Error("too many attempts")
	}
	code = c.issue("a@b.it")
	c.byEmail["a@b.it"].expires = time.Now().Add(-time.Second)
	if c.use("a@b.it", code) {
		t.Error("expired code accepted")
	}
}

func TestCleanEmail(t *testing.T) {
	for raw, want := range map[string]bool{
		" Anna@Example.com ": true, "anna": false, "a@b": false, "Anna <a@b.it>": false, "a@b.it\r\nBcc: c@d.it": false, "": false,
	} {
		if _, ok := cleanEmail(raw); ok != want {
			t.Errorf("%q: %v", raw, ok)
		}
	}
}

// A minimal mail server on this machine.
func TestSMTP(t *testing.T) {
	listener, err := net.Listen("tcp", "localhost:0")
	if err != nil {
		t.Fatal(err)
	}
	defer listener.Close()
	received := make(chan string, 1)
	go func() {
		conn, err := listener.Accept()
		if err != nil {
			return
		}
		defer conn.Close()
		reply := func(s string) { _, _ = conn.Write([]byte(s + "\r\n")) }
		reply("220 ready")
		var all strings.Builder
		data := false
		for lines := bufio.NewScanner(conn); lines.Scan(); {
			line := lines.Text()
			all.WriteString(line + "\n")
			switch {
			case data && line == ".":
				data = false
				reply("250 ok")
			case data:
			case line == "DATA":
				data = true
				reply("354 go")
			case line == "QUIT":
				reply("221 bye")
				received <- all.String()
				return
			default:
				reply("250 ok")
			}
		}
	}()
	_, port, _ := net.SplitHostPort(listener.Addr().String())
	m := SMTP{Host: "localhost", Port: port, From: mail.Address{Name: "Yatzo", Address: "yatzo@example.com"}}
	if err := m.Send("anna@example.com", codeMessage("it", "012345")); err != nil {
		t.Fatal(err)
	}
	got := <-received
	for _, want := range []string{"RCPT TO:<anna@example.com>", "Subject: =?utf-8?q?012345_=C3=A8", "From: \"Yatzo\" <yatzo@example.com>", "@example.com>\nMIME-Version", "\n012345\n"} {
		if !strings.Contains(got, want) {
			t.Errorf("missing %q in\n%s", want, got)
		}
	}
}

func TestMessages(t *testing.T) {
	m := SMTP{Host: "localhost", From: mail.Address{Name: "Yatzo", Address: "yatzo@example.com"}}
	for _, message := range []Message{codeMessage("it", "012345"), codeMessage("en", "012345"), passkeyMessage("it"), passkeyMessage("en")} {
		read, err := mail.ReadMessage(bytes.NewReader(m.encode("anna@example.com", message)))
		if err != nil {
			t.Fatal(err)
		}
		_, params, err := mime.ParseMediaType(read.Header.Get("Content-Type"))
		if err != nil {
			t.Fatal(err)
		}
		parts := multipart.NewReader(read.Body, params["boundary"])
		for _, want := range []struct{ kind, body string }{{"text/plain", message.Text}, {"text/html", message.HTML}} {
			part, err := parts.NextPart()
			if err != nil {
				t.Fatal(err)
			}
			body, _ := io.ReadAll(part) // it also decodes quoted-printable
			if got := strings.ReplaceAll(string(body), "\r\n", "\n"); !strings.HasPrefix(part.Header.Get("Content-Type"), want.kind) || got != want.body {
				t.Errorf("%s arrived as %s", want.kind, got)
			}
		}
		if strings.Contains(message.Subject, "012345") != strings.Contains(message.HTML, ">012345<") || strings.Contains(message.HTML, "http") {
			t.Errorf("unexpected content of %q", message.Subject)
		}
	}
}
