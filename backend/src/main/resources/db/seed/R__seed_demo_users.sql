-- Demo accounts for local development only. Not loaded with the "prod" profile
-- (spring.flyway.locations in application-prod.yaml excludes db/seed).
--   user@example.com  / user-password   (USER)
--   admin@example.com / admin-password  (ADMIN)
INSERT INTO users (email, display_name, password_hash, role)
VALUES
    ('user@example.com', 'Demo User',
     '{bcrypt}$2a$10$MjA9n3KmmfHXJLFVfpPEqeQH6rRHQ5.9VfutZasjzv09ZeY0lVFJS', 'USER'),
    ('admin@example.com', 'Demo Admin',
     '{bcrypt}$2a$10$ee8T4Ron.CWPmZZSLdXmD.sDddd37z8A80TtXEPXu4nNi2CfvG66S', 'ADMIN')
ON CONFLICT ((lower(email))) DO NOTHING;
