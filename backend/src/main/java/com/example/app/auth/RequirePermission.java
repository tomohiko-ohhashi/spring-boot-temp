package com.example.app.auth;

import com.example.app.user.Permission;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Only users whose role has this permission may call the annotated controller or method; others get
 * 403. Check permissions, not role names, so roles can be added or changed in the database ({@code
 * role_permissions}) without touching code.
 *
 * <pre>{@code
 * @RequirePermission(Permission.USER_WRITE)
 * @PutMapping(ApiPaths.ADMIN_USER_ROLE)
 * public UserResponse changeRole(...)
 * }</pre>
 *
 * <p>{@code {value}} is filled in by the {@code AnnotationTemplateExpressionDefaults} bean in
 * {@code SecurityConfig}.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAuthority('{value}')")
public @interface RequirePermission {
  /** Read by Spring Security when it expands {@code {value}}, never by our code. */
  @SuppressWarnings("UnusedReturnValue")
  Permission value();
}
