package com.example.app.storage;

import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Object storage settings ({@code app.storage.*}).
 *
 * @param bucket where every object goes
 * @param region the S3 region; S3-compatible stores usually accept any value
 * @param endpoint an S3-compatible store's address (SeaweedFS locally); empty for Amazon S3
 * @param accessKey static credentials for an S3-compatible store; empty for Amazon S3, where the
 *     ECS task role is used (the AWS default credentials chain)
 * @param secretKey see {@code accessKey}
 * @param createBucket create the bucket at startup if it is missing (local development and tests;
 *     on AWS, Terraform creates it)
 */
@ConfigurationProperties("app.storage")
public record StorageProperties(
    String bucket,
    @DefaultValue("us-east-1") String region,
    @Nullable URI endpoint,
    @Nullable String accessKey,
    @Nullable String secretKey,
    @DefaultValue("false") boolean createBucket) {}
