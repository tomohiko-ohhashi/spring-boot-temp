package com.example.app.ratelimit;

import com.example.app.common.ApiPaths;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Configuration(proxyBeanMethods = false)
class RateLimitConfig implements WebMvcConfigurer {

  private final RateLimiter limiter;

  RateLimitConfig(RateLimiter limiter) {
    this.limiter = limiter;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry
        .addInterceptor(new RateLimitInterceptor(limiter))
        .addPathPatterns(ApiPaths.API + "/**");
  }

  /** Fails startup on a {@code @RateLimit} naming a policy that is not configured (a typo). */
  @Bean
  SmartInitializingSingleton rateLimitNamesCheck(
      @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mapping,
      RateLimiter limiter) {
    return () ->
        mapping
            .getHandlerMethods()
            .forEach((info, method) -> {
              RateLimit limit = method.getMethodAnnotation(RateLimit.class);
              if (limit != null && !limiter.hasPolicy(limit.value())) {
                throw new IllegalStateException(
                    "@RateLimit(\"%s\") on %s: no such policy in app.rate-limits.policies"
                        .formatted(limit.value(), method));
              }
            });
  }
}
