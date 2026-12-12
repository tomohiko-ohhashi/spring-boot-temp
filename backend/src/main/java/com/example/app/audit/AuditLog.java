package com.example.app.audit;

import com.example.app.auth.AppUserPrincipal;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes the audit log. Call it where the change is made, inside the same transaction, so a change
 * is never saved without its record (and a rolled-back change leaves none):
 *
 * <pre>
 * audit.event(AuditAction.USER_ROLE_CHANGED)
 *     .target("user", user.id())
 *     .detail("from", user.role())
 *     .detail("to", role)
 *     .record();
 * </pre>
 *
 * <p>The actor is the logged-in user unless {@link Event#actor} says otherwise (logging in,
 * following an emailed link); the client IP and browser come from the current request. Never put
 * passwords, codes, tokens or message bodies in details: the log is read by people.
 */
@Service
public class AuditLog {

  private static final Logger log = LoggerFactory.getLogger(AuditLog.class);

  /** Longer user agents are cut; they are for telling devices apart, not for parsing. */
  private static final int MAX_USER_AGENT = 300;

  /** Number of audit events, tagged {@code action}. */
  public static final String METRIC = "app.audit.events";

  private final AuditEventMapper events;
  private final JsonMapper json;
  private final Clock clock;
  private final Duration retention;
  private final MeterRegistry meters;

  AuditLog(
      AuditEventMapper events,
      JsonMapper json,
      Clock clock,
      @Value("${app.audit.retention}") Duration retention,
      MeterRegistry meters) {
    this.events = events;
    this.json = json;
    this.clock = clock;
    this.retention = retention;
    this.meters = meters;
  }

  public Event event(AuditAction action) {
    return new Event(action);
  }

  /** Once a day, one instance: deletes events older than {@code app.audit.retention}. */
  @Scheduled(cron = "0 57 3 * * *")
  @SchedulerLock(name = "audit-event-cleanup")
  public void deleteOldEvents() {
    int deleted = events.deleteOlderThan(clock.instant().minus(retention));
    if (deleted > 0) {
      log.info("Deleted {} audit events older than {}", deleted, retention);
    }
  }

  /** One event being described; nothing is written until {@link #record()}. */
  public final class Event {

    private final AuditAction action;
    private @Nullable UUID actorId;
    private @Nullable String actorEmail;
    private boolean actorGiven;
    private @Nullable String targetType;
    private @Nullable String targetId;
    private final Map<String, Object> details = new LinkedHashMap<>();

    private Event(AuditAction action) {
      this.action = action;
    }

    /** Who did it, when that is not the logged-in user (or nobody is logged in yet). */
    public Event actor(@Nullable UUID id, @Nullable String email) {
      this.actorId = id;
      this.actorEmail = email;
      this.actorGiven = true;
      return this;
    }

    /** What it was done to, e.g. {@code ("user", id)} or {@code ("product", sku)}. */
    public Event target(String type, Object id) {
      this.targetType = type;
      this.targetId = id.toString();
      return this;
    }

    /** A fact worth keeping, e.g. a role before and after. Null values are left out. */
    public Event detail(String key, @Nullable Object value) {
      if (value != null) {
        details.put(key, value);
      }
      return this;
    }

    public void record() {
      if (!actorGiven) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserPrincipal user) {
          actorId = user.id();
          actorEmail = user.email();
        }
      }
      HttpServletRequest request = currentRequest();
      events.insert(
          action,
          actorId,
          actorEmail == null ? null : actorEmail.trim().toLowerCase(Locale.ROOT),
          targetType,
          targetId,
          request == null ? null : request.getRemoteAddr(),
          request == null ? null : userAgent(request),
          json.writeValueAsString(details));
      count(action);
    }
  }

  /**
   * Counts events as the metric {@value #METRIC}, tagged with the action, so a dashboard or alarm
   * can watch them (a burst of LOGIN_FAILED is someone guessing passwords). Counted once the
   * transaction commits: a rolled-back change did not happen.
   */
  private void count(AuditAction action) {
    Counter counter = meters.counter(METRIC, "action", action.name());
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              counter.increment();
            }
          });
    } else {
      counter.increment();
    }
  }

  private static @Nullable HttpServletRequest currentRequest() {
    return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
        ? attrs.getRequest()
        : null;
  }

  private static @Nullable String userAgent(HttpServletRequest request) {
    String agent = request.getHeader(HttpHeaders.USER_AGENT);
    if (agent == null || agent.isBlank()) {
      return null;
    }
    return agent.length() > MAX_USER_AGENT ? agent.substring(0, MAX_USER_AGENT) : agent;
  }
}
