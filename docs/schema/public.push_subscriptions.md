# public.push_subscriptions

## Description

Browsers that get Web Push notifications for a user

## Columns

| Name             | Type                     | Default  | Nullable | Children | Parents                         | Comment                                                                                        |
| ---------------- | ------------------------ | -------- | -------- | -------- | ------------------------------- | ---------------------------------------------------------------------------------------------- |
| id               | uuid                     | uuidv7() | false    |          |                                 |                                                                                                |
| user_id          | uuid                     |          | false    |          | [public.users](public.users.md) |                                                                                                |
| endpoint         | varchar(1000)            |          | false    |          |                                 | URL at the browser's push service to send to (secret: anyone with it can send)                 |
| p256dh           | varchar(100)             |          | false    |          |                                 | Browser's public key (P-256, base64url) that messages are encrypted for                        |
| auth             | varchar(50)              |          | false    |          |                                 | Browser's authentication secret (base64url)                                                    |
| vapid_public_key | varchar(100)             |          | false    |          |                                 | The server key it was made for; rows for an older key are not sent to                          |
| session_handle   | varchar(32)              |          | true     |          |                                 | Login session it was saved in (hash of the id); ending that session on purpose removes the row |
| user_agent       | varchar(500)             |          | true     |          |                                 |                                                                                                |
| created_at       | timestamp with time zone | now()    | false    |          |                                 |                                                                                                |
| last_seen_at     | timestamp with time zone | now()    | false    |          |                                 | Last time the browser confirmed it (each visit)                                                |

## Constraints

| Name                                         | Type        | Definition                                                   |
| -------------------------------------------- | ----------- | ------------------------------------------------------------ |
| push_subscriptions_auth_not_null             | n           | NOT NULL auth                                                |
| push_subscriptions_created_at_not_null       | n           | NOT NULL created_at                                          |
| push_subscriptions_endpoint_not_null         | n           | NOT NULL endpoint                                            |
| push_subscriptions_id_not_null               | n           | NOT NULL id                                                  |
| push_subscriptions_last_seen_at_not_null     | n           | NOT NULL last_seen_at                                        |
| push_subscriptions_p256dh_not_null           | n           | NOT NULL p256dh                                              |
| push_subscriptions_user_id_not_null          | n           | NOT NULL user_id                                             |
| push_subscriptions_vapid_public_key_not_null | n           | NOT NULL vapid_public_key                                    |
| push_subscriptions_user_id_fkey              | FOREIGN KEY | FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE |
| push_subscriptions_pkey                      | PRIMARY KEY | PRIMARY KEY (id)                                             |
| push_subscriptions_endpoint_key              | UNIQUE      | UNIQUE (endpoint)                                            |

## Indexes

| Name                                  | Definition                                                                                                   |
| ------------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| push_subscriptions_pkey               | CREATE UNIQUE INDEX push_subscriptions_pkey ON public.push_subscriptions USING btree (id)                    |
| push_subscriptions_endpoint_key       | CREATE UNIQUE INDEX push_subscriptions_endpoint_key ON public.push_subscriptions USING btree (endpoint)      |
| push_subscriptions_user_id_idx        | CREATE INDEX push_subscriptions_user_id_idx ON public.push_subscriptions USING btree (user_id)               |
| push_subscriptions_session_handle_idx | CREATE INDEX push_subscriptions_session_handle_idx ON public.push_subscriptions USING btree (session_handle) |

## Relations

```mermaid
erDiagram

"public.push_subscriptions" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"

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
