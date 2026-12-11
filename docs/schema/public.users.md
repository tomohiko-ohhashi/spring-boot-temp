# public.users

## Description

Application users (log in with email + password)

## Columns

| Name              | Type                     | Default                   | Nullable | Children                                                                      | Parents | Comment                                            |
| ----------------- | ------------------------ | ------------------------- | -------- | ----------------------------------------------------------------------------- | ------- | -------------------------------------------------- |
| id                | uuid                     | uuidv7()                  | false    | [public.notes](public.notes.md) [public.email_tokens](public.email_tokens.md) |         |                                                    |
| email             | varchar(254)             |                           | false    |                                                                               |         | Stored lower-cased; unique regardless of case      |
| display_name      | varchar(100)             |                           | false    |                                                                               |         |                                                    |
| password_hash     | varchar(255)             |                           | false    |                                                                               |         | DelegatingPasswordEncoder format, e.g. {bcrypt}... |
| role              | varchar(16)              | 'USER'::character varying | false    |                                                                               |         | USER or ADMIN                                      |
| enabled           | boolean                  | true                      | false    |                                                                               |         |                                                    |
| email_verified_at | timestamp with time zone |                           | true     |                                                                               |         | NULL until the confirmation link is opened         |
| created_at        | timestamp with time zone | now()                     | false    |                                                                               |         |                                                    |
| updated_at        | timestamp with time zone | now()                     | false    |                                                                               |         |                                                    |
| version           | bigint                   | 0                         | false    |                                                                               |         | Optimistic locking counter                         |

## Constraints

| Name                         | Type        | Definition                                                                                            |
| ---------------------------- | ----------- | ----------------------------------------------------------------------------------------------------- |
| users_created_at_not_null    | n           | NOT NULL created_at                                                                                   |
| users_display_name_not_null  | n           | NOT NULL display_name                                                                                 |
| users_email_not_null         | n           | NOT NULL email                                                                                        |
| users_enabled_not_null       | n           | NOT NULL enabled                                                                                      |
| users_id_not_null            | n           | NOT NULL id                                                                                           |
| users_password_hash_not_null | n           | NOT NULL password_hash                                                                                |
| users_role_check             | CHECK       | CHECK (((role)::text = ANY ((ARRAY['USER'::character varying, 'ADMIN'::character varying])::text[]))) |
| users_role_not_null          | n           | NOT NULL role                                                                                         |
| users_updated_at_not_null    | n           | NOT NULL updated_at                                                                                   |
| users_version_not_null       | n           | NOT NULL version                                                                                      |
| users_pkey                   | PRIMARY KEY | PRIMARY KEY (id)                                                                                      |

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

"public.users" {
  uuid id
  varchar_254_ email
  varchar_100_ display_name
  varchar_255_ password_hash
  varchar_16_ role
  boolean enabled
  timestamp_with_time_zone email_verified_at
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
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
