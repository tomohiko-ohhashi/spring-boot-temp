package com.example.app.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/**
 * Turns on Spring Framework's own {@code @Retryable} and {@code @ConcurrencyLimit} (no extra
 * library). Like {@code @Transactional}, they work on calls from other beans, not from the same
 * class.
 */
@Configuration(proxyBeanMethods = false)
@EnableResilientMethods
class ResilienceConfig {}
