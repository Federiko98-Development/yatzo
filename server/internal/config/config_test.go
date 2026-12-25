package config

import "testing"

func TestMailSecurity(t *testing.T) {
	cases := []struct{ port, security, password, want string }{
		{"", "", "x", "starttls"},
		{"465", "", "x", "tls"},
		{"2465", "tls", "x", "tls"},
		{"25", "none", "", "none"},
		{"25", "none", "x", ""}, // the password would travel in clear
		{"587", "ssl", "x", ""},
	}
	for _, c := range cases {
		t.Setenv("YATZO_SMTP_HOST", "smtp.example.com")
		t.Setenv("YATZO_SMTP_FROM", "yatzo@example.com")
		t.Setenv("YATZO_SMTP_PORT", c.port)
		t.Setenv("YATZO_SMTP_SECURITY", c.security)
		t.Setenv("YATZO_SMTP_PASSWORD", c.password)
		got, err := Load("test")
		if (err != nil) != (c.want == "") {
			t.Errorf("%+v: error %v", c, err)
		}
		if err == nil && got.SMTPSecurity != c.want {
			t.Errorf("%+v: got %q", c, got.SMTPSecurity)
		}
	}
}
