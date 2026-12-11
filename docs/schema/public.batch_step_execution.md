# public.batch_step_execution

## Description

Spring Batch: each step of a run, with read/write/skip counts

## Columns

| Name               | Type                        | Default | Nullable | Children                                                                      | Parents                                                     | Comment |
| ------------------ | --------------------------- | ------- | -------- | ----------------------------------------------------------------------------- | ----------------------------------------------------------- | ------- |
| step_execution_id  | bigint                      |         | false    | [public.batch_step_execution_context](public.batch_step_execution_context.md) |                                                             |         |
| version            | bigint                      |         | false    |                                                                               |                                                             |         |
| step_name          | varchar(100)                |         | false    |                                                                               |                                                             |         |
| job_execution_id   | bigint                      |         | false    |                                                                               | [public.batch_job_execution](public.batch_job_execution.md) |         |
| create_time        | timestamp without time zone |         | false    |                                                                               |                                                             |         |
| start_time         | timestamp without time zone |         | true     |                                                                               |                                                             |         |
| end_time           | timestamp without time zone |         | true     |                                                                               |                                                             |         |
| status             | varchar(10)                 |         | true     |                                                                               |                                                             |         |
| commit_count       | bigint                      |         | true     |                                                                               |                                                             |         |
| read_count         | bigint                      |         | true     |                                                                               |                                                             |         |
| filter_count       | bigint                      |         | true     |                                                                               |                                                             |         |
| write_count        | bigint                      |         | true     |                                                                               |                                                             |         |
| read_skip_count    | bigint                      |         | true     |                                                                               |                                                             |         |
| write_skip_count   | bigint                      |         | true     |                                                                               |                                                             |         |
| process_skip_count | bigint                      |         | true     |                                                                               |                                                             |         |
| rollback_count     | bigint                      |         | true     |                                                                               |                                                             |         |
| exit_code          | varchar(2500)               |         | true     |                                                                               |                                                             |         |
| exit_message       | varchar(2500)               |         | true     |                                                                               |                                                             |         |
| last_updated       | timestamp without time zone |         | true     |                                                                               |                                                             |         |

## Constraints

| Name                                            | Type        | Definition                                                                      |
| ----------------------------------------------- | ----------- | ------------------------------------------------------------------------------- |
| batch_step_execution_create_time_not_null       | n           | NOT NULL create_time                                                            |
| batch_step_execution_job_execution_id_not_null  | n           | NOT NULL job_execution_id                                                       |
| batch_step_execution_step_execution_id_not_null | n           | NOT NULL step_execution_id                                                      |
| batch_step_execution_step_name_not_null         | n           | NOT NULL step_name                                                              |
| batch_step_execution_version_not_null           | n           | NOT NULL version                                                                |
| job_exec_step_fk                                | FOREIGN KEY | FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id) |
| batch_step_execution_pkey                       | PRIMARY KEY | PRIMARY KEY (step_execution_id)                                                 |

## Indexes

| Name                      | Definition                                                                                                   |
| ------------------------- | ------------------------------------------------------------------------------------------------------------ |
| batch_step_execution_pkey | CREATE UNIQUE INDEX batch_step_execution_pkey ON public.batch_step_execution USING btree (step_execution_id) |

## Relations

```mermaid
erDiagram

"public.batch_step_execution_context" |o--|| "public.batch_step_execution" : "FOREIGN KEY (step_execution_id) REFERENCES batch_step_execution(step_execution_id)"
"public.batch_step_execution" }o--|| "public.batch_job_execution" : "FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id)"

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
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
