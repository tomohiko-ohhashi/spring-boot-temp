package com.example.app.user;

import com.example.app.common.PageQuery;
import com.example.app.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "admin")
public class AdminUserController {

  private final UserMapper users;

  AdminUserController(UserMapper users) {
    this.users = users;
  }

  /** All users, newest first. */
  @GetMapping
  @Transactional(readOnly = true)
  public PageResponse<UserResponse> list(@ParameterObject @Valid PageQuery page) {
    return PageResponse.of(users.findPage(page.size(), page.offset()), page, users.count())
        .map(UserResponse::from);
  }
}
