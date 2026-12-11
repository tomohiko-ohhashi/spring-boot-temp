-- Demo accounts for local development only. Not loaded with the "prod" profile
-- (spring.flyway.locations in application-prod.yaml excludes db/seed).
--   user@example.com  / user-password   (USER)
--   support@example.com / support-password  (SUPPORT)
--   admin@example.com / admin-password  (ADMIN)
INSERT INTO users (email, display_name, password_hash, role, email_verified_at)
VALUES
    ('user@example.com', 'Demo User',
     '{bcrypt}$2a$10$MjA9n3KmmfHXJLFVfpPEqeQH6rRHQ5.9VfutZasjzv09ZeY0lVFJS', 'USER', now()),
    ('support@example.com', 'Demo Support',
     '{bcrypt}$2a$10$iJnt1iOHA7yECyW8P3mksOtXBVLVEFdWAKPDPFs5nANpuEBNCNoie', 'SUPPORT', now()),
    ('admin@example.com', 'Demo Admin',
     '{bcrypt}$2a$10$ee8T4Ron.CWPmZZSLdXmD.sDddd37z8A80TtXEPXu4nNi2CfvG66S', 'ADMIN', now())
ON CONFLICT ((lower(email))) DO NOTHING;

-- They have agreed to the current terms (app.terms.version), so the app opens without asking.
INSERT INTO terms_acceptances (user_id, version, accepted_at)
SELECT id, '${terms_version}', now()
FROM users
WHERE lower(email) IN ('user@example.com', 'support@example.com', 'admin@example.com')
ON CONFLICT (user_id, version) DO NOTHING;
