// Package config reads the server configuration from environment variables.
package config

import (
	"encoding/base64"
	"encoding/hex"
	"fmt"
	"net/url"
	"os"
	"strings"
)

type Config struct {
	Addr        string
	PublicURL   string // e.g. https://yatzo.federicoraponi.it
	DatabaseURL string // empty: run without a database (local development only)
	WebDir      string
	Version     string

	RPID      string   // WebAuthn relying party ID: the host of PublicURL
	RPOrigins []string // web origin plus one origin per Android signing certificate

	AndroidPackage      string
	AndroidFingerprints []string // SHA-256, colon separated upper-case hex

	SpikeEnabled bool // exposes the phase 0 test endpoints
}

func Load(version string) (Config, error) {
	c := Config{
		Addr:           env("YATZO_ADDR", ":8080"),
		PublicURL:      strings.TrimRight(env("YATZO_PUBLIC_URL", "http://localhost:8080"), "/"),
		DatabaseURL:    os.Getenv("YATZO_DATABASE_URL"),
		WebDir:         env("YATZO_WEB_DIR", "web"),
		AndroidPackage: env("YATZO_ANDROID_PACKAGE", "it.federicoraponi.yatzo"),
		SpikeEnabled:   os.Getenv("YATZO_SPIKE") == "true",
		Version:        version,
	}

	u, err := url.Parse(c.PublicURL)
	if err != nil || u.Host == "" || (u.Scheme != "http" && u.Scheme != "https") {
		return c, fmt.Errorf("YATZO_PUBLIC_URL must be an http(s) origin, got %q", c.PublicURL)
	}
	if u.Path != "" || u.RawQuery != "" {
		return c, fmt.Errorf("YATZO_PUBLIC_URL must not contain a path, got %q", c.PublicURL)
	}
	c.RPID = u.Hostname()
	c.RPOrigins = []string{c.PublicURL}

	for _, raw := range strings.Split(os.Getenv("YATZO_ANDROID_CERT_SHA256"), ",") {
		raw = strings.TrimSpace(raw)
		if raw == "" {
			continue
		}
		sum, err := hex.DecodeString(strings.ReplaceAll(raw, ":", ""))
		if err != nil || len(sum) != 32 {
			return c, fmt.Errorf("YATZO_ANDROID_CERT_SHA256: %q is not a SHA-256 fingerprint", raw)
		}
		c.AndroidFingerprints = append(c.AndroidFingerprints, fingerprint(sum))
		// Android's Credential Manager reports this value as the WebAuthn origin.
		c.RPOrigins = append(c.RPOrigins, "android:apk-key-hash:"+base64.RawURLEncoding.EncodeToString(sum))
	}
	return c, nil
}

func fingerprint(sum []byte) string {
	parts := make([]string, len(sum))
	for i, b := range sum {
		parts[i] = fmt.Sprintf("%02X", b)
	}
	return strings.Join(parts, ":")
}

func env(key, fallback string) string {
	if v := os.Getenv(key); v != "" {
		return v
	}
	return fallback
}
