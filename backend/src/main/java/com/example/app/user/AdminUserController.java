package com.example.app.user;

import com.example.app.auth.AdminOnly;
import com.example.app.common.ApiPaths;
import com.example.app.common.PageQuery;
import com.example.app.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.ADMIN_USERS)
@AdminOnly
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
    return PageResponse.of(users.findPage(page.pageSize(), page.offset()), page, users.count())
        .map(UserResponse::from);
  }
}
