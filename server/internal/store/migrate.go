package store

import (
	"embed"
	"fmt"
	"io/fs"

	"gorm.io/gorm"
)

//go:embed migrations/*.sql
var migrations embed.FS

// migrate runs, in name order, the files that this database has not seen yet.
func migrate(db *gorm.DB) error {
	files, err := fs.Glob(migrations, "migrations/*.sql") // sorted
	if err != nil {
		return err
	}
	return db.Transaction(func(tx *gorm.DB) error {
		// Only one server at a time may migrate.
		if err := tx.Exec("SELECT pg_advisory_xact_lock(7246901)").Error; err != nil {
			return err
		}
		if err := tx.Exec("CREATE TABLE IF NOT EXISTS schema_migrations (name text PRIMARY KEY, applied_at timestamptz NOT NULL DEFAULT now())").Error; err != nil {
			return err
		}
		for _, file := range files {
			var done int64
			if err := tx.Table("schema_migrations").Where("name = ?", file).Count(&done).Error; err != nil {
				return err
			}
			if done > 0 {
				continue
			}
			sql, err := migrations.ReadFile(file)
			if err != nil {
				return err
			}
			if err := tx.Exec(string(sql)).Error; err != nil {
				return fmt.Errorf("%s: %w", file, err)
			}
			if err := tx.Exec("INSERT INTO schema_migrations (name) VALUES (?)", file).Error; err != nil {
				return err
			}
		}
		return nil
	})
}
