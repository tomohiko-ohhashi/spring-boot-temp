package com.example.app.config;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.auth.AppUserPrincipal;
import com.example.app.auth.DeviceSessions;
import com.example.app.auth.SessionsEndedEvent;
import com.example.app.auth.SocialLogin;
import com.example.app.common.ApiPaths;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * HTTP security for a browser-facing JSON API.
 *
 * <ul>
 *   <li>Authentication: server-side session (Spring Session JDBC) identified by an HttpOnly,
 *       SameSite=Lax cookie. No tokens are ever exposed to JavaScript.
 *   <li>CSRF: double-submit cookie ({@code XSRF-TOKEN} cookie → {@code X-XSRF-TOKEN} header).
 *   <li>Session fixation: the session id changes and the CSRF token rotates on login.
 *   <li>Social login: OAuth 2.0 / OpenID Connect, ending in the same kind of session ({@code
 *       SocialLogin}).
 *   <li>Brute force: repeated failures lock out that email from that client IP ({@code
 *       app.security.*}, {@code LoginThrottle}).
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfig {

  /** Lets {@code @RequirePermission(Permission.X)} expand to {@code hasAuthority('X')}. */
  @Bean
  static AnnotationTemplateExpressionDefaults annotationTemplateExpressionDefaults() {
    return new AnnotationTemplateExpressionDefaults();
  }

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      CookieCsrfTokenRepository csrfTokenRepository,
      ProblemResponseWriter problemResponses,
      ApplicationEventPublisher events,
      AuditLog audit,
      SocialLogin socialLogin) {
    http.authorizeHttpRequests(auth ->
            auth.requestMatchers(
                    HttpMethod.GET,
                    ApiPaths.AUTH_CSRF,
                    ApiPaths.SETTINGS_PUBLIC,
                    ApiPaths.AUTH_SOCIAL,
                    ApiPaths.AUTH_SOCIAL_START + "/*",
                    ApiPaths.AUTH_SOCIAL_CALLBACK + "/*")
                .permitAll()
                .requestMatchers(
                    HttpMethod.POST,
                    ApiPaths.AUTH_LOGIN,
                    ApiPaths.AUTH_REGISTER,
                    ApiPaths.AUTH_VERIFY_EMAIL,
                    ApiPaths.AUTH_PASSWORD_RESET,
                    ApiPaths.AUTH_PASSWORD_RESET_CONFIRM,
                    ApiPaths.AUTH_PASSKEY_OPTIONS,
                    ApiPaths.AUTH_PASSKEY,
                    ApiPaths.AUTH_SOCIAL_CODE,
                    ApiPaths.ACCOUNT_EMAIL_CONFIRM)
                .permitAll()
                .requestMatchers(ApiPaths.HEALTH + "/**", ApiPaths.ACTUATOR_INFO)
                .permitAll()
                // Webhooks authenticate with a signature over the body (integration.webhook).
                .requestMatchers(HttpMethod.POST, ApiPaths.WEBHOOKS + "/**")
                .permitAll()
                .requestMatchers(
                    ApiPaths.OPENAPI_DOCS + "/**",
                    ApiPaths.SWAGGER_UI + "/**",
                    ApiPaths.SWAGGER_UI_HTML)
                .permitAll()
                .requestMatchers(ApiPaths.ERROR)
                .permitAll()
                .anyRequest()
                .authenticated())
        .csrf(csrf ->
            csrf.spa()
                .csrfTokenRepository(csrfTokenRepository)
                // Called by servers, not browsers: no cookies to ride on, and the signature
                // already proves the sender.
                .ignoringRequestMatchers(ApiPaths.WEBHOOKS + "/**"))
        .formLogin(AbstractHttpConfigurer::disable)
        // Google, GitHub, OpenID Connect (auth.SocialLogin).
        .oauth2Login(socialLogin::configure)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(logout ->
            logout
                .logoutUrl(ApiPaths.AUTH_LOGOUT)
                // Runs before the session is invalidated: tells features tied to this device.
                .addLogoutHandler((request, response, authentication) -> {
                  if (authentication != null
                      && authentication.getPrincipal() instanceof AppUserPrincipal user) {
                    audit.event(AuditAction.LOGOUT).actor(user.id(), user.email()).record();
                  }
                  HttpSession session = request.getSession(false);
                  if (session != null) {
                    events.publishEvent(
                        new SessionsEndedEvent(List.of(DeviceSessions.handle(session.getId()))));
                  }
                })
                .logoutSuccessHandler(
                    new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
        .exceptionHandling(ex ->
            ex.authenticationEntryPoint(problemResponses).accessDeniedHandler(problemResponses))
        .headers(headers ->
            headers.addHeaderWriter(
                new DelegatingRequestMatcherHeaderWriter(
                    PathPatternRequestMatcher.withDefaults().matcher(ApiPaths.API + "/**"),
                    new StaticHeadersWriter(
                        "Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))));
    return http.build();
  }

  @Bean
  CookieCsrfTokenRepository csrfTokenRepository(SecurityProperties properties) {
    CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
    repository.setCookieCustomizer(
        cookie -> cookie.secure(properties.secureCookies()).sameSite("Lax").path("/"));
    return repository;
  }

  /** Applied by the login endpoint: new session id + new CSRF token. */
  @Bean
  SessionAuthenticationStrategy sessionAuthenticationStrategy(
      CookieCsrfTokenRepository csrfTokenRepository) {
    return new CompositeSessionAuthenticationStrategy(
        List.of(
            new ChangeSessionIdAuthenticationStrategy(),
            new CsrfAuthenticationStrategy(csrfTokenRepository)));
  }

  @Bean
  AuthenticationManager authenticationManager(
      UserDetailsService userDetailsService,
      PasswordEncoder passwordEncoder,
      AuthenticationEventPublisher eventPublisher) {
    // An account without a password (made with a social login) cannot log in with one: it looks
    // like an unknown email, so nobody learns which accounts have none.
    DaoAuthenticationProvider provider =
        new DaoAuthenticationProvider(username -> {
          UserDetails user = userDetailsService.loadUserByUsername(username);
          if (user.getPassword() == null) {
            throw new UsernameNotFoundException("No password set");
          }
          return user;
        });
    provider.setPasswordEncoder(passwordEncoder);
    ProviderManager manager = new ProviderManager(provider);
    manager.setAuthenticationEventPublisher(eventPublisher);
    return manager;
  }

  @Bean
  AuthenticationEventPublisher authenticationEventPublisher(ApplicationEventPublisher publisher) {
    return new DefaultAuthenticationEventPublisher(publisher);
  }

  /** Stores hashes as {@code {bcrypt}...} so the algorithm can be upgraded later. */
  @Bean
  PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }
}
