# public.notes

## Description

Sample feature: notes, visible only to their owner

## Columns

| Name       | Type                     | Default  | Nullable | Children                                              | Parents                         | Comment                                            |
| ---------- | ------------------------ | -------- | -------- | ----------------------------------------------------- | ------------------------------- | -------------------------------------------------- |
| id         | uuid                     | uuidv7() | false    | [public.note_attachments](public.note_attachments.md) |                                 |                                                    |
| owner_id   | uuid                     |          | false    |                                                       | [public.users](public.users.md) |                                                    |
| title      | varchar(200)             |          | false    |                                                       |                                 |                                                    |
| body       | text                     | ''::text | false    |                                                       |                                 |                                                    |
| created_at | timestamp with time zone | now()    | false    |                                                       |                                 |                                                    |
| updated_at | timestamp with time zone | now()    | false    |                                                       |                                 |                                                    |
| version    | bigint                   | 0        | false    |                                                       |                                 | Optimistic locking counter (409 on a stale update) |

## Constraints

| Name                      | Type        | Definition                                                    |
| ------------------------- | ----------- | ------------------------------------------------------------- |
| notes_body_not_null       | n           | NOT NULL body                                                 |
| notes_created_at_not_null | n           | NOT NULL created_at                                           |
| notes_id_not_null         | n           | NOT NULL id                                                   |
| notes_owner_id_not_null   | n           | NOT NULL owner_id                                             |
| notes_title_not_null      | n           | NOT NULL title                                                |
| notes_updated_at_not_null | n           | NOT NULL updated_at                                           |
| notes_version_not_null    | n           | NOT NULL version                                              |
| notes_owner_id_fkey       | FOREIGN KEY | FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE |
| notes_pkey                | PRIMARY KEY | PRIMARY KEY (id)                                              |

## Indexes

| Name                          | Definition                                                                                                  |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------- |
| notes_pkey                    | CREATE UNIQUE INDEX notes_pkey ON public.notes USING btree (id)                                             |
| notes_owner_id_updated_at_idx | CREATE INDEX notes_owner_id_updated_at_idx ON public.notes USING btree (owner_id, updated_at DESC, id DESC) |
| notes_title_trgm_idx          | CREATE INDEX notes_title_trgm_idx ON public.notes USING gin (title gin_trgm_ops)                            |
| notes_body_trgm_idx           | CREATE INDEX notes_body_trgm_idx ON public.notes USING gin (body gin_trgm_ops)                              |

## Relations

```mermaid
erDiagram

"public.note_attachments" }o--|| "public.notes" : "FOREIGN KEY (note_id) REFERENCES notes(id) ON DELETE CASCADE"
"public.notes" }o--|| "public.users" : "FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE"

"public.notes" {
  uuid id
  uuid owner_id FK
  varchar_200_ title
  text body
  timestamp_with_time_zone created_at
  timestamp_with_time_zone updated_at
  bigint version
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
