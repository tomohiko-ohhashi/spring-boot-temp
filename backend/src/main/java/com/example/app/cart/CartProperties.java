package com.example.app.cart;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cart settings ({@code app.cart.*}).
 *
 * @param ttl how long an untouched cart is kept; every change starts the clock again
 * @param maxLines how many different products one cart may hold
 */
@ConfigurationProperties("app.cart")
public record CartProperties(@DefaultValue("7d") Duration ttl, @DefaultValue("50") int maxLines) {}
