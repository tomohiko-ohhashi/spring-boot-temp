# public.email_tokens

## Description

One-time links sent by email

## Columns

| Name       | Type                     | Default | Nullable | Children | Parents                         | Comment                                             |
| ---------- | ------------------------ | ------- | -------- | -------- | ------------------------------- | --------------------------------------------------- |
| token_hash | bytea                    |         | false    |          |                                 | SHA-256 of the token in the link                    |
| user_id    | uuid                     |         | false    |          | [public.users](public.users.md) |                                                     |
| purpose    | varchar(32)              |         | false    |          |                                 | VERIFY_EMAIL, RESET_PASSWORD or CHANGE_EMAIL        |
| new_email  | varchar(254)             |         | true     |          |                                 | CHANGE_EMAIL only: the address the link was sent to |
| expires_at | timestamp with time zone |         | false    |          |                                 |                                                     |
| created_at | timestamp with time zone |         | false    |          |                                 |                                                     |

## Constraints

| Name                             | Type        | Definition                                                                                                                                                   |
| -------------------------------- | ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| email_tokens_created_at_not_null | n           | NOT NULL created_at                                                                                                                                          |
| email_tokens_expires_at_not_null | n           | NOT NULL expires_at                                                                                                                                          |
| email_tokens_new_email_check     | CHECK       | CHECK ((((purpose)::text = 'CHANGE_EMAIL'::text) = (new_email IS NOT NULL)))                                                                                 |
| email_tokens_purpose_check       | CHECK       | CHECK (((purpose)::text = ANY ((ARRAY['VERIFY_EMAIL'::character varying, 'RESET_PASSWORD'::character varying, 'CHANGE_EMAIL'::character varying])::text[]))) |
| email_tokens_purpose_not_null    | n           | NOT NULL purpose                                                                                                                                             |
| email_tokens_token_hash_not_null | n           | NOT NULL token_hash                                                                                                                                          |
| email_tokens_user_id_not_null    | n           | NOT NULL user_id                                                                                                                                             |
| email_tokens_user_id_fkey        | FOREIGN KEY | FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE                                                                                                 |
| email_tokens_pkey                | PRIMARY KEY | PRIMARY KEY (token_hash)                                                                                                                                     |
| email_tokens_user_purpose_key    | UNIQUE      | UNIQUE (user_id, purpose)                                                                                                                                    |

## Indexes

| Name                          | Definition                                                                                              |
| ----------------------------- | ------------------------------------------------------------------------------------------------------- |
| email_tokens_pkey             | CREATE UNIQUE INDEX email_tokens_pkey ON public.email_tokens USING btree (token_hash)                   |
| email_tokens_user_purpose_key | CREATE UNIQUE INDEX email_tokens_user_purpose_key ON public.email_tokens USING btree (user_id, purpose) |
| email_tokens_expires_at_idx   | CREATE INDEX email_tokens_expires_at_idx ON public.email_tokens USING btree (expires_at)                |

## Relations

```mermaid
erDiagram

"public.email_tokens" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"

"public.email_tokens" {
  bytea token_hash
  uuid user_id FK
  varchar_32_ purpose
  varchar_254_ new_email
  timestamp_with_time_zone expires_at
  timestamp_with_time_zone created_at
}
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
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
