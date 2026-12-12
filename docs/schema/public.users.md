# public.users

## Description

Application users (log in with email + password, a passkey or a social login)

## Columns

| Name              | Type                     | Default                   | Nullable | Children                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      | Parents                         | Comment                                                                                   |
| ----------------- | ------------------------ | ------------------------- | -------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------- | ----------------------------------------------------------------------------------------- |
| id                | uuid                     | uuidv7()                  | false    | [public.notes](public.notes.md) [public.email_tokens](public.email_tokens.md) [public.user_totp](public.user_totp.md) [public.user_backup_codes](public.user_backup_codes.md) [public.passkey_users](public.passkey_users.md) [public.passkeys](public.passkeys.md) [public.terms_acceptances](public.terms_acceptances.md) [public.notifications](public.notifications.md) [public.note_attachments](public.note_attachments.md) [public.push_subscriptions](public.push_subscriptions.md) [public.app_settings](public.app_settings.md) [public.user_identities](public.user_identities.md) |                                 |                                                                                           |
| email             | varchar(254)             |                           | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 | Stored lower-cased; unique regardless of case                                             |
| display_name      | varchar(100)             |                           | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 |                                                                                           |
| password_hash     | varchar(255)             |                           | true     |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 | DelegatingPasswordEncoder format, e.g. {bcrypt}...; NULL: no password (social login only) |
| role              | varchar(16)              | 'USER'::character varying | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               | [public.roles](public.roles.md) | One of roles.name                                                                         |
| enabled           | boolean                  | true                      | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 | false: an admin disabled the account; it cannot log in                                    |
| locale            | varchar(8)               | 'en'::character varying   | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 | Language of the app and of emails: en or ja (Languages.java)                              |
| email_verified_at | timestamp with time zone |                           | true     |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 | NULL until the confirmation link is opened                                                |
| last_login_at     | timestamp with time zone |                           | true     |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 | Last successful login (any method); NULL if never                                         |
| created_at        | timestamp with time zone | now()                     | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 |                                                                                           |
| updated_at        | timestamp with time zone | now()                     | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 |                                                                                           |
| version           | bigint                   | 0                         | false    |                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                                 | Optimistic locking counter                                                                |

## Constraints

| Name                        | Type        | Definition                                |
| --------------------------- | ----------- | ----------------------------------------- |
| users_created_at_not_null   | n           | NOT NULL created_at                       |
| users_display_name_not_null | n           | NOT NULL display_name                     |
| users_email_not_null        | n           | NOT NULL email                            |
| users_enabled_not_null      | n           | NOT NULL enabled                          |
| users_id_not_null           | n           | NOT NULL id                               |
| users_locale_not_null       | n           | NOT NULL locale                           |
| users_role_not_null         | n           | NOT NULL role                             |
| users_updated_at_not_null   | n           | NOT NULL updated_at                       |
| users_version_not_null      | n           | NOT NULL version                          |
| users_role_fkey             | FOREIGN KEY | FOREIGN KEY (role) REFERENCES roles(name) |
| users_pkey                  | PRIMARY KEY | PRIMARY KEY (id)                          |

## Indexes

| Name            | Definition                                                                             |
| --------------- | -------------------------------------------------------------------------------------- |
| users_pkey      | CREATE UNIQUE INDEX users_pkey ON public.users USING btree (id)                        |
| users_email_key | CREATE UNIQUE INDEX users_email_key ON public.users USING btree (lower((email)::text)) |

## Relations

```mermaid
erDiagram

"public.notes" }o--|| "public.users" : "FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE"
"public.email_tokens" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.user_totp" |o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.user_backup_codes" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.passkey_users" |o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.passkeys" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.terms_acceptances" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.notifications" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.note_attachments" }o--|| "public.users" : "FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE"
"public.push_subscriptions" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.app_settings" }o--o| "public.users" : "FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL"
"public.user_identities" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.users" }o--|| "public.roles" : "FOREIGN KEY (role) REFERENCES roles(name)"

"public.users" {
  uuid id
  varchar_254_ email
  varchar_100_ display_name
  varchar_255_ password_hash
  varchar_16_ role FK
  boolean enabled
  varchar_8_ locale
  timestamp_with_time_zone email_verified_at
  timestamp_with_time_zone last_login_at
  timestamp_with_time_zone created_at
  timestamp_with_time_zone updated_at
  bigint version
}
"public.notes" {
  uuid id
  uuid owner_id FK
  varchar_200_ title
  text body
  timestamp_with_time_zone created_at
  timestamp_with_time_zone updated_at
  bigint version
}
"public.email_tokens" {
  bytea token_hash
  uuid user_id FK
  varchar_32_ purpose
  varchar_254_ new_email
  timestamp_with_time_zone expires_at
  timestamp_with_time_zone created_at
}
"public.user_totp" {
  uuid user_id FK
  bytea secret
  timestamp_with_time_zone enabled_at
  bigint last_used_step
  timestamp_with_time_zone created_at
}
"public.user_backup_codes" {
  uuid user_id FK
  bytea code_hash
  timestamp_with_time_zone used_at
}
"public.passkey_users" {
  uuid user_id FK
  bytea user_handle
}
"public.passkeys" {
  bytea credential_id
  uuid user_id FK
  bytea public_key
  bigint signature_count
  boolean uv_initialized
  boolean backup_eligible
  boolean backup_state
  varchar_200_ transports
  varchar_32_ credential_type
  bytea attestation_object
  bytea attestation_client_data_json
  varchar_100_ label
  timestamp_with_time_zone created_at
  timestamp_with_time_zone last_used_at
}
"public.terms_acceptances" {
  uuid user_id FK
  varchar_50_ version
  timestamp_with_time_zone accepted_at
}
"public.notifications" {
  uuid id
  uuid user_id FK
  varchar_200_ title
  text body
  varchar_500_ link
  timestamp_with_time_zone created_at
  timestamp_with_time_zone read_at
}
"public.note_attachments" {
  uuid id
  uuid note_id FK
  uuid owner_id FK
  varchar_255_ file_name
  varchar_100_ content_type
  bigint size_bytes
  varchar_500_ object_key
  timestamp_with_time_zone created_at
}
"public.push_subscriptions" {
  uuid id
  uuid user_id FK
  varchar_1000_ endpoint
  varchar_100_ p256dh
  varchar_50_ auth
  varchar_100_ vapid_public_key
  varchar_32_ session_handle
  varchar_500_ user_agent
  timestamp_with_time_zone created_at
  timestamp_with_time_zone last_seen_at
}
"public.app_settings" {
  varchar_64_ key
  varchar_2000_ value
  timestamp_with_time_zone updated_at
  uuid updated_by FK
  bigint version
}
"public.user_identities" {
  varchar_32_ provider
  varchar_255_ subject
  uuid user_id FK
  varchar_254_ email
  timestamp_with_time_zone created_at
  timestamp_with_time_zone last_used_at
}
"public.roles" {
  varchar_16_ name
  varchar_200_ description
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
