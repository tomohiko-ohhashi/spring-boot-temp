# public.note_attachments

## Description

Files attached to notes; the content is in object storage

## Columns

| Name         | Type                     | Default  | Nullable | Children | Parents                         | Comment                                                                    |
| ------------ | ------------------------ | -------- | -------- | -------- | ------------------------------- | -------------------------------------------------------------------------- |
| id           | uuid                     | uuidv7() | false    |          |                                 |                                                                            |
| note_id      | uuid                     |          | false    |          | [public.notes](public.notes.md) |                                                                            |
| owner_id     | uuid                     |          | false    |          | [public.users](public.users.md) | The note's owner, so every query can be scoped by user                     |
| file_name    | varchar(255)             |          | false    |          |                                 | The name the user uploaded it with (shown, never used as a path)           |
| content_type | varchar(100)             |          | false    |          |                                 | Checked against the file's first bytes on upload                           |
| size_bytes   | bigint                   |          | false    |          |                                 |                                                                            |
| object_key   | varchar(500)             |          | false    |          |                                 | users/\<owner\>/notes/\<note\>/\<attachment id\>: no user input in the key |
| created_at   | timestamp with time zone | now()    | false    |          |                                 |                                                                            |

## Constraints

| Name                                   | Type        | Definition                                                    |
| -------------------------------------- | ----------- | ------------------------------------------------------------- |
| note_attachments_content_type_not_null | n           | NOT NULL content_type                                         |
| note_attachments_created_at_not_null   | n           | NOT NULL created_at                                           |
| note_attachments_file_name_not_null    | n           | NOT NULL file_name                                            |
| note_attachments_id_not_null           | n           | NOT NULL id                                                   |
| note_attachments_note_id_not_null      | n           | NOT NULL note_id                                              |
| note_attachments_object_key_not_null   | n           | NOT NULL object_key                                           |
| note_attachments_owner_id_not_null     | n           | NOT NULL owner_id                                             |
| note_attachments_size_bytes_check      | CHECK       | CHECK ((size_bytes >= 0))                                     |
| note_attachments_size_bytes_not_null   | n           | NOT NULL size_bytes                                           |
| note_attachments_owner_id_fkey         | FOREIGN KEY | FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE |
| note_attachments_note_id_fkey          | FOREIGN KEY | FOREIGN KEY (note_id) REFERENCES notes(id) ON DELETE CASCADE  |
| note_attachments_pkey                  | PRIMARY KEY | PRIMARY KEY (id)                                              |
| note_attachments_object_key_key        | UNIQUE      | UNIQUE (object_key)                                           |

## Indexes

| Name                            | Definition                                                                                                 |
| ------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| note_attachments_pkey           | CREATE UNIQUE INDEX note_attachments_pkey ON public.note_attachments USING btree (id)                      |
| note_attachments_object_key_key | CREATE UNIQUE INDEX note_attachments_object_key_key ON public.note_attachments USING btree (object_key)    |
| note_attachments_note_id_idx    | CREATE INDEX note_attachments_note_id_idx ON public.note_attachments USING btree (note_id, created_at, id) |
| note_attachments_owner_id_idx   | CREATE INDEX note_attachments_owner_id_idx ON public.note_attachments USING btree (owner_id)               |

## Relations

```mermaid
erDiagram

"public.note_attachments" }o--|| "public.notes" : "FOREIGN KEY (note_id) REFERENCES notes(id) ON DELETE CASCADE"
"public.note_attachments" }o--|| "public.users" : "FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE"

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
"public.notes" {
  uuid id
  uuid owner_id FK
  varchar_200_ title
  text body
  timestamp_with_time_zone created_at
  timestamp_with_time_zone updated_at
  bigint version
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
