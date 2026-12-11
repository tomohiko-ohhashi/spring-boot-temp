package com.example.app.ratelimit;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.common.TooManyRequestsException;
import com.example.app.ratelimit.RateLimitProperties.By;
import com.example.app.ratelimit.RateLimitProperties.Policy;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Counts calls in Valkey (see {@code ratelimit/gcra.lua}), so a limit holds across every backend
 * instance. Keys look like {@code rate:sign-up:203.0.113.7} or {@code rate:api:<user id>} and
 * expire on their own.
 *
 * <p>When Valkey cannot be reached, calls are let through (and logged): a cache outage should not
 * take the whole API down. The WAF's per-IP limits in front of the app still apply on AWS.
 */
@Service
public class RateLimiter {

  private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

  private static final RedisScript<Long> GCRA =
      RedisScript.of(new ClassPathResource("ratelimit/gcra.lua"), Long.class);

  private final StringRedisTemplate redis;
  private final RateLimitProperties properties;
  private volatile boolean enabled;

  RateLimiter(StringRedisTemplate redis, RateLimitProperties properties) {
    this.redis = redis;
    this.properties = properties;
    this.enabled = properties.enabled();
  }

  /**
   * Counts one call against the policy, for the caller of this request.
   *
   * @throws TooManyRequestsException over the limit, with how long to wait
   * @throws IllegalStateException for a policy that is not configured
   */
  public void check(String policyName, HttpServletRequest request) {
    if (!enabled) {
      return;
    }
    Policy policy = properties.policies().get(policyName);
    if (policy == null) {
      throw new IllegalStateException("No rate limit policy named " + policyName);
    }
    Duration wait = acquire(policyName, policy, subject(policy.by(), request));
    if (wait != null) {
      throw new TooManyRequestsException(
          "Too many requests. Try again in " + inWords(wait) + ".", wait);
    }
  }

  /** Whether a policy of this name exists ({@code @RateLimit} names are checked at startup). */
  boolean hasPolicy(String name) {
    return properties.policies().containsKey(name);
  }

  /** Turns every limit on or off (tests; production uses {@code app.rate-limits.enabled}). */
  void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  /** Null when the call is allowed, else how long until the next one would be. */
  private @Nullable Duration acquire(String name, Policy policy, String subject) {
    long period = policy.period().toNanos() / 1000;
    long interval = Math.max(1, period / policy.limit());
    try {
      long wait =
          redis.execute(
              GCRA,
              List.of("rate:" + name + ":" + subject),
              Long.toString(interval),
              Long.toString(period));
      return wait <= 0 ? null : Duration.ofNanos(wait * 1000);
    } catch (DataAccessException e) {
      log.warn("Rate limit {} not checked, Valkey unavailable: {}", name, e.getMessage());
      return null;
    }
  }

  /** "20 seconds", "3 minutes", "2 hours": rounded up, so the user never comes back too early. */
  static String inWords(Duration wait) {
    long seconds = Math.max(1, (wait.toMillis() + 999) / 1000);
    if (seconds < 60) {
      return plural(seconds, "second");
    }
    long minutes = (seconds + 59) / 60;
    if (minutes < 60) {
      return plural(minutes, "minute");
    }
    return plural((minutes + 59) / 60, "hour");
  }

  private static String plural(long n, String unit) {
    return n + " " + unit + (n == 1 ? "" : "s");
  }

  private static String subject(By by, HttpServletRequest request) {
    if (by == By.USER) {
      Authentication auth = SecurityContextHolder.getContext().getAuthentication();
      if (auth != null && auth.getPrincipal() instanceof AppUserPrincipal user) {
        return user.id().toString();
      }
    }
    // Resolved by Tomcat from X-Forwarded-For, trusting only private-network proxies.
    return request.getRemoteAddr();
  }
}
