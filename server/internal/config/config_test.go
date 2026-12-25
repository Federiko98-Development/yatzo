package config

import (
	"strings"
	"testing"
)

func TestLoadDerivesOrigins(t *testing.T) {
	t.Setenv("YATZO_PUBLIC_URL", "https://yatzo.example.com/")
	t.Setenv("YATZO_ANDROID_CERT_SHA256", strings.TrimSuffix(strings.Repeat("ab:", 32), ":"))
	c, err := Load("test")
	if err != nil {
		t.Fatal(err)
	}
	if c.RPID != "yatzo.example.com" {
		t.Errorf("RPID = %q", c.RPID)
	}
	want := []string{
		"https://yatzo.example.com",
		"android:apk-key-hash:q6urq6urq6urq6urq6urq6urq6urq6urq6urq6urq6s",
	}
	if strings.Join(c.RPOrigins, " ") != strings.Join(want, " ") {
		t.Errorf("RPOrigins = %q, want %q", c.RPOrigins, want)
	}
	if !strings.HasPrefix(c.AndroidFingerprints[0], "AB:AB:") {
		t.Errorf("fingerprint not normalised: %q", c.AndroidFingerprints[0])
	}
}

func TestLoadRejectsInvalidValues(t *testing.T) {
	for name, kv := range map[string][2]string{
		"url without scheme": {"YATZO_PUBLIC_URL", "yatzo.example.com"},
		"url with path":      {"YATZO_PUBLIC_URL", "https://example.com/app"},
		"short fingerprint":  {"YATZO_ANDROID_CERT_SHA256", "AB:CD"},
	} {
		t.Run(name, func(t *testing.T) {
			t.Setenv(kv[0], kv[1])
			if _, err := Load("test"); err == nil {
				t.Error("expected an error")
			}
		})
	}
}
