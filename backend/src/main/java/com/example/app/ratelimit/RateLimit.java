package com.example.app.ratelimit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Limits how often a controller method may be called, by the policy of this name in {@code
 * app.rate-limits.policies} (how many, over how long, and per user or per client IP). It comes on
 * top of the {@code api} policy that every API call counts against.
 *
 * <pre>
 * &#64;RateLimit("sign-up")
 * &#64;PostMapping(ApiPaths.AUTH_REGISTER)
 * public UserResponse register(...)
 * </pre>
 *
 * <p>An unknown name stops the application at startup.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

  /** The policy's name in {@code app.rate-limits.policies}. */
  String value();
}
