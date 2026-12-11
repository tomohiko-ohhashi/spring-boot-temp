package com.example.app.audit;

import com.example.app.audit.AuditDtos.AuditEventResponse;
import com.example.app.auth.RequirePermission;
import com.example.app.common.ApiPaths;
import com.example.app.common.Cursor;
import com.example.app.common.CursorPage;
import com.example.app.common.CursorQuery;
import com.example.app.user.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@RestController
@Tag(name = "admin")
@RequirePermission(Permission.AUDIT_READ)
public class AuditController {

  private static final TypeReference<Map<String, Object>> DETAILS = new TypeReference<>() {};

  private final AuditEventMapper events;
  private final JsonMapper json;

  AuditController(AuditEventMapper events, JsonMapper json) {
    this.events = events;
    this.json = json;
  }

  @Operation(
      summary = "The audit log, newest first",
      description = "Logins, account changes and what admins did. Filters combine with AND.")
  @GetMapping(ApiPaths.ADMIN_AUDIT_EVENTS)
  @Transactional(readOnly = true)
  public CursorPage<AuditEventResponse> listAuditEvents(
      @ParameterObject @Valid AuditFilter filter, @ParameterObject @Valid CursorQuery page) {
    Cursor.Position after = Cursor.decode(page.cursor());
    List<AuditEvent> rows =
        events.findPage(
            filter,
            filter.emailPrefix(),
            after == null ? null : after.timestamp(),
            after == null ? null : after.id(),
            page.pageSize() + 1);
    return CursorPage.of(rows, page.pageSize(), e -> CursorPage.at(e.occurredAt(), e.id()))
        .map(this::toResponse);
  }

  private AuditEventResponse toResponse(AuditEvent e) {
    return new AuditEventResponse(
        e.id(),
        e.occurredAt(),
        e.action(),
        e.actorId(),
        e.actorEmail(),
        e.targetType(),
        e.targetId(),
        e.clientIp(),
        e.userAgent(),
        json.readValue(e.details(), DETAILS));
  }
}
