package com.example.app.batch;

import com.example.app.attachment.AttachmentService;
import com.example.app.storage.ObjectStorage;
import com.example.app.storage.ObjectStorage.StoredObject;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.IteratorItemReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * The {@code orphanFiles} job: deletes files in storage that no attachment row points to.
 *
 * <p>They should not exist, but can: the server can stop between storing an upload and writing its
 * row, or a row can be restored from a backup without its file and the other way round. The job
 * reads every key under {@code users/} (S3 lists them 1,000 at a time), skips files younger than
 * {@code app.batch.orphan-files.min-age} (an upload may be in progress), asks the database which of
 * each chunk of 500 are known, and deletes the rest.
 *
 * <p>Run it locally with {@code ./gradlew bootRun --args='--spring.profiles.active=batch
 * --spring.batch.job.name=orphanFiles'}. It is safe to run any time, and again after a failure:
 * every run starts over (a new run id), since listing again is cheap.
 */
@Configuration(proxyBeanMethods = false)
class OrphanFilesJobConfig {

  static final String JOB_NAME = "orphanFiles";

  private static final Logger log = LoggerFactory.getLogger(OrphanFilesJobConfig.class);
  private static final int CHUNK_SIZE = 500;

  @Bean
  Job orphanFiles(JobRepository jobRepository, Step deleteOrphanFiles) {
    return new JobBuilder(JOB_NAME, jobRepository)
        .incrementer(new RunIdIncrementer()) // a new instance on every run
        .start(deleteOrphanFiles)
        .build();
  }

  @Bean
  Step deleteOrphanFiles(
      JobRepository jobRepository,
      PlatformTransactionManager transactionManager,
      IteratorItemReader<StoredObject> storedFiles,
      OldEnough oldEnough,
      ItemWriter<String> unknownFileDeleter) {
    return new StepBuilder("deleteOrphanFiles", jobRepository)
        .<StoredObject, String>chunk(CHUNK_SIZE)
        .transactionManager(transactionManager)
        .reader(storedFiles)
        .processor(oldEnough)
        .writer(unknownFileDeleter)
        .build();
  }

  /** Step-scoped, so every run lists the bucket afresh. */
  @Bean
  @StepScope
  IteratorItemReader<StoredObject> storedFiles(ObjectStorage storage) {
    return new IteratorItemReader<>(storage.list("users/"));
  }

  @Bean
  @StepScope
  OldEnough oldEnough(Clock clock, @Value("${app.batch.orphan-files.min-age}") Duration minAge) {
    return new OldEnough(clock.instant().minus(minAge));
  }

  /**
   * Keeps files old enough to be sure no upload is still writing their row (null = skip). Not
   * final: the step scope wraps it in a subclass proxy.
   */
  static class OldEnough implements ItemProcessor<StoredObject, String> {

    private final Instant cutoff;

    OldEnough(Instant cutoff) {
      this.cutoff = cutoff;
    }

    @Override
    public @Nullable String process(StoredObject file) {
      return file.lastModified().isBefore(cutoff) ? file.key() : null;
    }
  }

  @Bean
  ItemWriter<String> unknownFileDeleter(AttachmentService attachments, ObjectStorage storage) {
    return chunk -> {
      List<String> keys = List.copyOf(chunk.getItems());
      Set<String> known = attachments.knownObjectKeys(keys);
      List<String> orphans = keys.stream().filter(key -> !known.contains(key)).toList();
      if (!orphans.isEmpty()) {
        storage.deleteAll(orphans);
        log.info("Deleted {} files that no attachment points to", orphans.size());
      }
    };
  }
}
