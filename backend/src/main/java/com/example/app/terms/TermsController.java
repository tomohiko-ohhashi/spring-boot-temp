package com.example.app.terms;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.common.ApiPaths;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in user's agreement to the terms of service and privacy policy. */
@RestController
@Tag(name = "account")
public class TermsController {

  private final TermsService terms;

  TermsController(TermsService terms) {
    this.terms = terms;
  }

  @Operation(summary = "Whether the user agreed to the current terms")
  @GetMapping(ApiPaths.ACCOUNT_TERMS)
  public TermsDtos.TermsStatusResponse termsStatus(
      @AuthenticationPrincipal AppUserPrincipal principal) {
    return terms.status(principal.id());
  }

  @Operation(
      summary = "Agree to the current terms",
      description = "409 when the version is not the current one (the terms changed meanwhile).")
  @PostMapping(ApiPaths.ACCOUNT_TERMS)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void acceptTerms(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @Valid @RequestBody TermsDtos.AcceptTermsRequest body) {
    terms.accept(principal.id(), body.version());
  }
}
