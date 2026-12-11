package com.example.app.user;

import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Filters of the admin user list; leave a field out to not filter by it.
 *
 * @param q part of the email address or display name
 * @param role only users with this role
 * @param enabled only enabled (true) or disabled (false) users
 */
public record UserSearch(
    @Nullable @Size(max = 100) String q, @Nullable Role role, @Nullable Boolean enabled) {}
