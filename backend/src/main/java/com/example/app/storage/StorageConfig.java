package com.example.app.storage;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

@Configuration(proxyBeanMethods = false)
class StorageConfig {

  @Bean(destroyMethod = "close")
  S3Client s3Client(StorageProperties properties) {
    S3ClientBuilder builder = S3Client.builder().region(Region.of(properties.region()));
    if (properties.endpoint() != null) {
      // S3-compatible stores serve buckets as paths (http://host/bucket/key), not subdomains.
      builder.endpointOverride(properties.endpoint()).forcePathStyle(true);
    }
    String accessKey = properties.accessKey();
    String secretKey = properties.secretKey();
    if (accessKey != null && !accessKey.isBlank() && secretKey != null) {
      builder.credentialsProvider(
          StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)));
    } else {
      builder.credentialsProvider(DefaultCredentialsProvider.builder().build());
    }
    return builder.build();
  }
}
