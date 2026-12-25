// Package store owns the PostgreSQL connection.
package store

import (
	"context"
	"fmt"
	"time"

	"gorm.io/driver/postgres"
	"gorm.io/gorm"
)

type Store struct{ db *gorm.DB }

// Open connects to PostgreSQL, retrying while the database container starts.
func Open(ctx context.Context, dsn string) (*Store, error) {
	var lastErr error
	for range 15 {
		db, err := gorm.Open(postgres.Open(dsn), &gorm.Config{})
		if err == nil {
			s := &Store{db: db}
			if err = s.Ping(ctx); err == nil {
				return s, nil
			}
			_ = s.Close()
		}
		lastErr = err
		select {
		case <-ctx.Done():
			return nil, ctx.Err()
		case <-time.After(2 * time.Second):
		}
	}
	return nil, fmt.Errorf("database unreachable: %w", lastErr)
}

func (s *Store) Ping(ctx context.Context) error {
	conn, err := s.db.DB()
	if err != nil {
		return err
	}
	ctx, cancel := context.WithTimeout(ctx, 2*time.Second)
	defer cancel()
	return conn.PingContext(ctx)
}

func (s *Store) Close() error {
	conn, err := s.db.DB()
	if err != nil {
		return err
	}
	return conn.Close()
}
