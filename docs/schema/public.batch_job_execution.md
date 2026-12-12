# public.batch_job_execution

## Description

Spring Batch: each run of a job instance, with its status and exit code

## Columns

| Name             | Type                        | Default | Nullable | Children                                                                                                                                                                                                            | Parents                                                   | Comment |
| ---------------- | --------------------------- | ------- | -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------- | ------- |
| job_execution_id | bigint                      |         | false    | [public.batch_job_execution_params](public.batch_job_execution_params.md) [public.batch_step_execution](public.batch_step_execution.md) [public.batch_job_execution_context](public.batch_job_execution_context.md) |                                                           |         |
| version          | bigint                      |         | true     |                                                                                                                                                                                                                     |                                                           |         |
| job_instance_id  | bigint                      |         | false    |                                                                                                                                                                                                                     | [public.batch_job_instance](public.batch_job_instance.md) |         |
| create_time      | timestamp without time zone |         | false    |                                                                                                                                                                                                                     |                                                           |         |
| start_time       | timestamp without time zone |         | true     |                                                                                                                                                                                                                     |                                                           |         |
| end_time         | timestamp without time zone |         | true     |                                                                                                                                                                                                                     |                                                           |         |
| status           | varchar(10)                 |         | true     |                                                                                                                                                                                                                     |                                                           |         |
| exit_code        | varchar(2500)               |         | true     |                                                                                                                                                                                                                     |                                                           |         |
| exit_message     | varchar(2500)               |         | true     |                                                                                                                                                                                                                     |                                                           |         |
| last_updated     | timestamp without time zone |         | true     |                                                                                                                                                                                                                     |                                                           |         |

## Constraints

| Name                                          | Type        | Definition                                                                   |
| --------------------------------------------- | ----------- | ---------------------------------------------------------------------------- |
| batch_job_execution_create_time_not_null      | n           | NOT NULL create_time                                                         |
| batch_job_execution_job_execution_id_not_null | n           | NOT NULL job_execution_id                                                    |
| batch_job_execution_job_instance_id_not_null  | n           | NOT NULL job_instance_id                                                     |
| job_inst_exec_fk                              | FOREIGN KEY | FOREIGN KEY (job_instance_id) REFERENCES batch_job_instance(job_instance_id) |
| batch_job_execution_pkey                      | PRIMARY KEY | PRIMARY KEY (job_execution_id)                                               |

## Indexes

| Name                     | Definition                                                                                                |
| ------------------------ | --------------------------------------------------------------------------------------------------------- |
| batch_job_execution_pkey | CREATE UNIQUE INDEX batch_job_execution_pkey ON public.batch_job_execution USING btree (job_execution_id) |

## Relations

```mermaid
erDiagram

"public.batch_job_execution_params" }o--|| "public.batch_job_execution" : "FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id)"
"public.batch_step_execution" }o--|| "public.batch_job_execution" : "FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id)"
"public.batch_job_execution_context" |o--|| "public.batch_job_execution" : "FOREIGN KEY (job_execution_id) REFERENCES batch_job_execution(job_execution_id)"
"public.batch_job_execution" }o--|| "public.batch_job_instance" : "FOREIGN KEY (job_instance_id) REFERENCES batch_job_instance(job_instance_id)"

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
"public.batch_job_execution_context" {
  bigint job_execution_id FK
  varchar_2500_ short_context
  text serialized_context
}
"public.batch_job_instance" {
  bigint job_instance_id
  bigint version
  varchar_100_ job_name
  varchar_32_ job_key
}
```

---

> Generated by [tbls](https://github.com/k1LoW/tbls)
