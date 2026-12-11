package com.example.app.ratelimit;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Rate limit settings ({@code app.rate-limits.*}).
 *
 * @param enabled false turns every limit off
 * @param policies by name: {@code api} applies to every API call, the others to the methods that
 *     name them in {@link RateLimit}
 */
@ConfigurationProperties("app.rate-limits")
public record RateLimitProperties(
    @DefaultValue("true") boolean enabled, Map<String, Policy> policies) {

  /** The policy every API call counts against, when configured. */
  public static final String API = "api";

  /**
   * At most {@code limit} calls per {@code period}, counted per {@code by}. Calls may come all at
   * once; after that they are let through evenly, one every {@code period / limit}.
   */
  public record Policy(int limit, Duration period, @DefaultValue("USER") By by) {

    public Policy {
      if (limit < 1 || period.isNegative() || period.isZero()) {
        throw new IllegalArgumentException("A rate limit needs a limit >= 1 and a period > 0.");
      }
    }
  }

  /** Whose calls are counted together. */
  public enum By {
    /** The logged-in user; the client IP when nobody is logged in. */
    USER,
    /** The client IP, also for logged-in users (sign-up, sign-in: nobody is logged in yet). */
    IP
  }
}
