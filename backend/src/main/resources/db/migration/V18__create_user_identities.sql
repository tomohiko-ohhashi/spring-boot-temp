-- Social logins (com.example.app.auth.Social*): the account at Google, GitHub or an OpenID Connect
-- provider that a user logs in with. One per provider per user.
CREATE TABLE user_identities (
    provider     varchar(32)  NOT NULL,
    -- The provider's id for the person ("sub" in OpenID Connect, the numeric id at GitHub). Never
    -- the email: addresses change and can be reassigned.
    subject      varchar(255) NOT NULL,
    user_id      uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    email        varchar(254),
    created_at   timestamptz  NOT NULL,
    last_used_at timestamptz  NOT NULL,
    PRIMARY KEY (provider, subject),
    CONSTRAINT user_identities_user_provider_key UNIQUE (user_id, provider)
);

COMMENT ON TABLE user_identities IS 'Social login accounts (Google, GitHub, OpenID Connect) linked to users';
COMMENT ON COLUMN user_identities.provider IS 'Registration id: google, github or oidc (SocialProvider.java)';
COMMENT ON COLUMN user_identities.subject IS 'The provider''s stable id for the person';
COMMENT ON COLUMN user_identities.email IS 'The address the provider gave when last used; shown to the user only';
