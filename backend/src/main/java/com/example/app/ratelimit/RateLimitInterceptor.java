package com.example.app.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Runs before every API handler, after Spring Security (so the user is known): counts the call
 * against the {@code api} policy, and against the method's {@link RateLimit} policy if it has one.
 * Going over either answers 429 with {@code Retry-After}.
 */
class RateLimitInterceptor implements HandlerInterceptor {

  private final RateLimiter limiter;
  private final boolean limitEveryCall;

  RateLimitInterceptor(RateLimiter limiter) {
    this.limiter = limiter;
    this.limitEveryCall = limiter.hasPolicy(RateLimitProperties.API);
  }

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (handler instanceof HandlerMethod method) {
      RateLimit limit = method.getMethodAnnotation(RateLimit.class);
      if (limit != null) {
        limiter.check(limit.value(), request);
      }
    }
    if (limitEveryCall) {
      limiter.check(RateLimitProperties.API, request);
    }
    return true;
  }
}
