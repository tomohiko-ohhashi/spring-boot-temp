# app

## Tables

| Name                                                                          | Columns | Comment                                                                               | Type       |
| ----------------------------------------------------------------------------- | ------- | ------------------------------------------------------------------------------------- | ---------- |
| [public.roles](public.roles.md)                                               | 2       | Roles a user can have (one per user)                                                  | BASE TABLE |
| [public.role_permissions](public.role_permissions.md)                         | 2       | Which role has which permission (com.example.app.user.Permission)                     | BASE TABLE |
| [public.users](public.users.md)                                               | 12      | Application users (log in with email + password, a passkey or a social login)         | BASE TABLE |
| [public.notes](public.notes.md)                                               | 7       | Sample feature: notes, visible only to their owner                                    | BASE TABLE |
| [public.spring_session](public.spring_session.md)                             | 7       | Spring Session JDBC: one row per HTTP session                                         | BASE TABLE |
| [public.spring_session_attributes](public.spring_session_attributes.md)       | 3       | Spring Session JDBC: serialized session attributes                                    | BASE TABLE |
| [public.login_attempts](public.login_attempts.md)                             | 5       | Failed logins per (email, client IP) for the lockout                                  | BASE TABLE |
| [public.products](public.products.md)                                         | 8       | Sample catalog for the cart (carts themselves live in Valkey)                         | BASE TABLE |
| [public.email_tokens](public.email_tokens.md)                                 | 6       | One-time links sent by email                                                          | BASE TABLE |
| [public.user_totp](public.user_totp.md)                                       | 5       | Authenticator app (TOTP) of a user                                                    | BASE TABLE |
| [public.user_backup_codes](public.user_backup_codes.md)                       | 3       | Backup codes for two-factor authentication                                            | BASE TABLE |
| [public.passkey_users](public.passkey_users.md)                               | 2       | WebAuthn user handle of a user with passkeys                                          | BASE TABLE |
| [public.passkeys](public.passkeys.md)                                         | 14      | Passkeys (WebAuthn credentials) users log in with                                     | BASE TABLE |
| [public.terms_acceptances](public.terms_acceptances.md)                       | 3       | Agreements to the terms of service and privacy policy                                 | BASE TABLE |
| [public.notifications](public.notifications.md)                               | 7       | In-app notifications, visible only to their user                                      | BASE TABLE |
| [public.note_attachments](public.note_attachments.md)                         | 8       | Files attached to notes; the content is in object storage                             | BASE TABLE |
| [public.shedlock](public.shedlock.md)                                         | 4       | Locks of scheduled jobs (ShedLock), one row per job                                   | BASE TABLE |
| [public.task_queue](public.task_queue.md)                                     | 8       | Background tasks; a row is deleted once its task succeeds                             | BASE TABLE |
| [public.batch_job_instance](public.batch_job_instance.md)                     | 4       | Spring Batch: one row per job and set of identifying parameters                       | BASE TABLE |
| [public.batch_job_execution](public.batch_job_execution.md)                   | 10      | Spring Batch: each run of a job instance, with its status and exit code               | BASE TABLE |
| [public.batch_job_execution_params](public.batch_job_execution_params.md)     | 5       | Spring Batch: the parameters of each run                                              | BASE TABLE |
| [public.batch_step_execution](public.batch_step_execution.md)                 | 19      | Spring Batch: each step of a run, with read/write/skip counts                         | BASE TABLE |
| [public.batch_step_execution_context](public.batch_step_execution_context.md) | 3       | Spring Batch: state a step saves to restart where it stopped                          | BASE TABLE |
| [public.batch_job_execution_context](public.batch_job_execution_context.md)   | 3       | Spring Batch: state a run saves to restart where it stopped                           | BASE TABLE |
| [public.push_subscriptions](public.push_subscriptions.md)                     | 10      | Browsers that get Web Push notifications for a user                                   | BASE TABLE |
| [public.webhook_events](public.webhook_events.md)                             | 4       | Webhook events already received (idempotency); kept for 30 days                       | BASE TABLE |
| [public.audit_events](public.audit_events.md)                                 | 10      | Audit log (com.example.app.audit): append-only, expired after app.audit.retention     | BASE TABLE |
| [public.app_settings](public.app_settings.md)                                 | 5       | Settings changed on the admin screen; a missing row means the default in Setting.java | BASE TABLE |
| [public.user_identities](public.user_identities.md)                           | 6       | Social login accounts (Google, GitHub, OpenID Connect) linked to users                | BASE TABLE |

## Stored procedures and functions

| Name                                             | ReturnType | Arguments                                                                 | Type     |
| ------------------------------------------------ | ---------- | ------------------------------------------------------------------------- | -------- |
| public.set_limit                                 | float4     | real                                                                      | FUNCTION |
| public.show_limit                                | float4     |                                                                           | FUNCTION |
| public.show_trgm                                 | _text      | text                                                                      | FUNCTION |
| public.similarity                                | float4     | text, text                                                                | FUNCTION |
| public.similarity_op                             | bool       | text, text                                                                | FUNCTION |
| public.word_similarity                           | float4     | text, text                                                                | FUNCTION |
| public.word_similarity_op                        | bool       | text, text                                                                | FUNCTION |
| public.word_similarity_commutator_op             | bool       | text, text                                                                | FUNCTION |
| public.similarity_dist                           | float4     | text, text                                                                | FUNCTION |
| public.word_similarity_dist_op                   | float4     | text, text                                                                | FUNCTION |
| public.word_similarity_dist_commutator_op        | float4     | text, text                                                                | FUNCTION |
| public.gtrgm_in                                  | gtrgm      | cstring                                                                   | FUNCTION |
| public.gtrgm_out                                 | cstring    | gtrgm                                                                     | FUNCTION |
| public.gtrgm_consistent                          | bool       | internal, text, smallint, oid, internal                                   | FUNCTION |
| public.gtrgm_distance                            | float8     | internal, text, smallint, oid, internal                                   | FUNCTION |
| public.gtrgm_compress                            | internal   | internal                                                                  | FUNCTION |
| public.gtrgm_decompress                          | internal   | internal                                                                  | FUNCTION |
| public.gtrgm_penalty                             | internal   | internal, internal, internal                                              | FUNCTION |
| public.gtrgm_picksplit                           | internal   | internal, internal                                                        | FUNCTION |
| public.gtrgm_union                               | gtrgm      | internal, internal                                                        | FUNCTION |
| public.gtrgm_same                                | internal   | gtrgm, gtrgm, internal                                                    | FUNCTION |
| public.gin_extract_value_trgm                    | internal   | text, internal                                                            | FUNCTION |
| public.gin_extract_query_trgm                    | internal   | text, internal, smallint, internal, internal, internal, internal          | FUNCTION |
| public.gin_trgm_consistent                       | bool       | internal, smallint, text, integer, internal, internal, internal, internal | FUNCTION |
| public.gin_trgm_triconsistent                    | char       | internal, smallint, text, integer, internal, internal, internal           | FUNCTION |
| public.strict_word_similarity                    | float4     | text, text                                                                | FUNCTION |
| public.strict_word_similarity_op                 | bool       | text, text                                                                | FUNCTION |
| public.strict_word_similarity_commutator_op      | bool       | text, text                                                                | FUNCTION |
| public.strict_word_similarity_dist_op            | float4     | text, text                                                                | FUNCTION |
| public.strict_word_similarity_dist_commutator_op | float4     | text, text                                                                | FUNCTION |
| public.gtrgm_options                             | void       | internal                                                                  | FUNCTION |
| public.audit_events_no_update                    | trigger    |                                                                           | FUNCTION |

## Relations

```mermaid
erDiagram

"public.role_permissions" }o--|| "public.roles" : "FOREIGN KEY (role) REFERENCES roles(name) ON DELETE CASCADE"
"public.users" }o--|| "public.roles" : "FOREIGN KEY (role) REFERENCES roles(name)"
"public.notes" }o--|| "public.users" : "FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE"
"public.spring_session_attributes" }o--|| "public.spring_session" : "FOREIGN KEY (session_primary_id) REFERENCES spring_session(primary_id) ON DELETE CASCADE"
"public.email_tokens" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.user_totp" |o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.user_backup_codes" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.passkey_users" |o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.passkeys" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.terms_acceptances" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.notifications" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.note_attachments" }o--|| "public.users" : "FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE"
"public.note_attachments" }o--|| "public.notes" : "FOREIGN KEY (note_id) REFERENCES notes(id) ON DELETE CASCADE"
"public.batch_job_execution" }o--|| "public.batch_job_instance" : "FOREIGN KEY (job_instance_id) REFERENCES batch_job_instance(job_instance_id)"
"public.batch_job_execution_params" }o--|| "public.batch_job_execution" : "FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id)"
"public.batch_step_execution" }o--|| "public.batch_job_execution" : "FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id)"
"public.batch_step_execution_context" |o--|| "public.batch_step_execution" : "FOREIGN KEY (step_execution_id) REFERENCES batch_step_execution(step_execution_id)"
"public.batch_job_execution_context" |o--|| "public.batch_job_execution" : "FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id)"
"public.push_subscriptions" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"
"public.app_settings" }o--o| "public.users" : "FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL"
"public.user_identities" }o--|| "public.users" : "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"

"public.roles" {
  varchar_16_ name
  varchar_200_ description
}
"public.role_permissions" {
  varchar_16_ role FK
  varchar_64_ permission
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
"public.notes" {
  uuid id
  uuid owner_id FK
  varchar_200_ title
  text body
  timestamp_with_time_zone created_at
  timestamp_with_time_zone updated_at
  bigint version
}
"public.spring_session" {
  character_36_ primary_id
  character_36_ session_id
  bigint creation_time
  bigint last_access_time
  integer max_inactive_interval
  bigint expiry_time
  varchar_100_ principal_name
}
"public.spring_session_attributes" {
  character_36_ session_primary_id FK
  varchar_200_ attribute_name
  bytea attribute_bytes
}
"public.login_attempts" {
  varchar_254_ email
  varchar_45_ client_ip
  integer failed_count
  timestamp_with_time_zone locked_until
  timestamp_with_time_zone last_failed_at
}
"public.products" {
  uuid id
  varchar_64_ sku
  varchar_200_ name
  integer price
  boolean active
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
"public.shedlock" {
  varchar_64_ name
  timestamp_with_time_zone lock_until
  timestamp_with_time_zone locked_at
  varchar_255_ locked_by
}
"public.task_queue" {
  uuid id
  varchar_100_ type
  jsonb payload
  timestamp_with_time_zone run_at
  integer attempts
  text last_error
  timestamp_with_time_zone failed_at
  timestamp_with_time_zone created_at
}
"public.batch_job_instance" {
  bigint job_instance_id
  bigint version
  varchar_100_ job_name
  varchar_32_ job_key
}
"public.batch_job_execution" {
  bigint job_execution_id
  bigint version
  bigint job_instance_id FK
  timestamp_without_time_zone create_time
  timestamp_without_time_zone start_time
  timestamp_without_time_zone end_time
  varchar_10_ status
  varchar_2500_ exit_code
  varchar_2500_ exit_message
  timestamp_without_time_zone last_updated
}
"public.batch_job_execution_params" {
  bigint job_execution_id FK
  varchar_100_ parameter_name
  varchar_100_ parameter_type
  varchar_2500_ parameter_value
  character_1_ identifying
}
"public.batch_step_execution" {
  bigint step_execution_id
  bigint version
  varchar_100_ step_name
  bigint job_execution_id FK
  timestamp_without_time_zone create_time
  timestamp_without_time_zone start_time
  timestamp_without_time_zone end_time
  varchar_10_ status
  bigint commit_count
  bigint read_count
  bigint filter_count
  bigint write_count
  bigint read_skip_count
  bigint write_skip_count
  bigint process_skip_count
  bigint rollback_count
  varchar_2500_ exit_code
  varchar_2500_ exit_message
  timestamp_without_time_zone last_updated
}
"public.batch_step_execution_context" {
  bigint step_execution_id FK
  varchar_2500_ short_context
  text serialized_context
}
"public.batch_job_execution_context" {
  bigint job_execution_id FK
  varchar_2500_ short_context
  text serialized_context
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
"public.webhook_events" {
  varchar_50_ source
  varchar_200_ event_id
  varchar_100_ type
  timestamp_with_time_zone received_at
}
"public.audit_events" {
  uuid id
  timestamp_with_time_zone occurred_at
  varchar_64_ action
  uuid actor_id
  varchar_254_ actor_email
  varchar_32_ target_type
  varchar_64_ target_id
  varchar_45_ client_ip
  varchar_300_ user_agent
  jsonb details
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
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
