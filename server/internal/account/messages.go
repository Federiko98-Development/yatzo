package account

import (
	"bytes"
	_ "embed"
	"html/template"
	"strings"
)

//go:embed email.html
var emailHTML string

var emailPage = template.Must(template.New("email").Parse(emailHTML))

// letter is the content of an email. Code is optional.
type letter struct {
	Lang, Title, Intro, Code, Note string
}

func (l letter) message(subject string) Message {
	parts := []string{l.Intro, l.Code, l.Note}
	if l.Code == "" {
		parts = []string{l.Intro, l.Note}
	}
	var html bytes.Buffer
	_ = emailPage.Execute(&html, l) // a fixed template with fixed fields
	return Message{Subject: subject, Text: strings.Join(parts, "\n\n") + "\n", HTML: html.String()}
}

func codeMessage(language, code string) Message {
	if language == "en" {
		return letter{
			"en", "Your code", "Type this code in Yatzo to sign in:", code,
			"It works once, for 10 minutes. If you did not ask for it, ignore this email.",
		}.message(code + " is your Yatzo code")
	}
	return letter{
		"it", "Il tuo codice", "Scrivi questo codice in Yatzo per accedere:", code,
		"Vale una volta sola, per 10 minuti. Se non l'hai chiesto tu, ignora questa email.",
	}.message(code + " è il tuo codice Yatzo")
}

func passkeyMessage(language string) Message {
	if language == "en" {
		return letter{
			"en", "New passkey", "A passkey has been added to your Yatzo account.", "",
			"If it was not you, sign in with a code by email and remove it from the profile.",
		}.message("New passkey on your Yatzo account")
	}
	return letter{
		"it", "Nuova passkey", "È stata aggiunta una passkey al tuo account Yatzo.", "",
		"Se non la riconosci, accedi con un codice via email e rimuovila dal profilo.",
	}.message("Nuova passkey sul tuo account Yatzo")
}
