-- Add an application role to every user. Existing accounts become regular users.
ALTER TABLE users
  ADD COLUMN IF NOT EXISTS role VARCHAR(20) NOT NULL DEFAULT 'USER';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'ck_users_role'
  ) THEN
    ALTER TABLE users
      ADD CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN'));
  END IF;
END $$;

-- V2 contains placeholder hashes, so replace them with BCrypt hashes for the
-- local demo accounts. These hashes were generated independently (cost 10).
UPDATE users
SET password = '$2a$10$43pg/EyWf0wei/LlrtF8PumYT5dVf07o/7A1tR2CBXkVV1GtDVdRm'
WHERE username = 'alice';

UPDATE users
SET password = '$2a$10$QTt1ERd3jd7jmTfZMtWWEOo0bK4NsUv2ORjfHg/44ZbhoY7edwf3C'
WHERE username = 'bob';

INSERT INTO users (id, username, password, display_name, role)
VALUES (
  '00000000-0000-0000-0000-000000000001',
  'admin',
  '$2a$10$nOELfVtVx5Qyg5WmXtMVYOZXd.Ajx41oXvsJ10Vpv24ojAW1nZ2JW',
  'Admin',
  'ADMIN'
)
ON CONFLICT DO NOTHING;
