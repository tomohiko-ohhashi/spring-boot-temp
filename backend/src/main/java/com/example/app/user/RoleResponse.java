package com.example.app.user;

import java.util.List;

/** A role as the admin screen shows it. */
public record RoleResponse(Role name, String description, List<Permission> permissions) {}
