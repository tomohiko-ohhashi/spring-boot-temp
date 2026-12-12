# public.passkeys

## Description

Passkeys (WebAuthn credentials) users log in with

## Columns

| Name                         | Type                     | Default | Nullable | Children | Parents                         | Comment                                                                                      |
| ---------------------------- | ------------------------ | ------- | -------- | -------- | ------------------------------- | -------------------------------------------------------------------------------------------- |
| credential_id                | bytea                    |         | false    |          |                                 |                                                                                              |
| user_id                      | uuid                     |         | false    |          | [public.users](public.users.md) |                                                                                              |
| public_key                   | bytea                    |         | false    |          |                                 | COSE public key; the private key never leaves the authenticator                              |
| signature_count              | bigint                   |         | false    |          |                                 | Counter from the authenticator (0 for synced passkeys)                                       |
| uv_initialized               | boolean                  |         | false    |          |                                 |                                                                                              |
| backup_eligible              | boolean                  |         | false    |          |                                 |                                                                                              |
| backup_state                 | boolean                  |         | false    |          |                                 | Whether the passkey is synced to other devices (iCloud Keychain, Google Password Manager...) |
| transports                   | varchar(200)             |         | false    |          |                                 |                                                                                              |
| credential_type              | varchar(32)              |         | true     |          |                                 |                                                                                              |
| attestation_object           | bytea                    |         | true     |          |                                 |                                                                                              |
| attestation_client_data_json | bytea                    |         | true     |          |                                 |                                                                                              |
| label                        | varchar(100)             |         | false    |          |                                 | Name the user gave it                                                                        |
| created_at                   | timestamp with time zone |         | false    |          |                                 |                                                                                              |
| last_used_at                 | timestamp with time zone |         | false    |          |                                 |                                                                                              |

## Constraints

| Name                              | Type        | Definition                                                   |
| --------------------------------- | ----------- | ------------------------------------------------------------ |
| passkeys_backup_eligible_not_null | n           | NOT NULL backup_eligible                                     |
| passkeys_backup_state_not_null    | n           | NOT NULL backup_state                                        |
| passkeys_created_at_not_null      | n           | NOT NULL created_at                                          |
| passkeys_credential_id_not_null   | n           | NOT NULL credential_id                                       |
| passkeys_label_not_null           | n           | NOT NULL label                                               |
| passkeys_last_used_at_not_null    | n           | NOT NULL last_used_at                                        |
| passkeys_public_key_not_null      | n           | NOT NULL public_key                                          |
| passkeys_signature_count_not_null | n           | NOT NULL signature_count                                     |
| passkeys_transports_not_null      | n           | NOT NULL transports                                          |
| passkeys_user_id_not_null         | n           | NOT NULL user_id                                             |
| passkeys_uv_initialized_not_null  | n           | NOT NULL uv_initialized                                      |
| passkeys_user_id_fkey             | FOREIGN KEY | FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE |
| passkeys_pkey                     | PRIMARY KEY | PRIMARY KEY (credential_id)                                  |

## Indexes

| Name                 | Definition                                                                       |
| -------------------- | -------------------------------------------------------------------------------- |
| passkeys_pkey        | CREATE UNIQUE INDEX passkeys_pkey ON public.passkeys USING btree (credential_id) |
| passkeys_user_id_idx | CREATE INDEX passkeys_user_id_idx ON public.passkeys USING btree (user_id)       |

## Relations

```mermaid
erDiagram

"public.passkeys" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"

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
