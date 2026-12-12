package com.example.app.queue;

import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.support.ScheduledTaskObservationContext;

/**
 * Every instance polls the queue every second; a trace for each poll would bury the interesting
 * ones (and cost money in X-Ray). Only the tasks themselves are traced ({@link
 * QueueWorker#TASK_OBSERVATION}). Other scheduled jobs, which run rarely, keep their traces.
 */
@Configuration(proxyBeanMethods = false)
class QueueObservations {

  @Bean
  ObservationPredicate skipQueuePolling() {
    return (name, context) ->
        !(context instanceof ScheduledTaskObservationContext scheduled
            && scheduled.getTargetClass() == QueueWorker.class);
  }
}
