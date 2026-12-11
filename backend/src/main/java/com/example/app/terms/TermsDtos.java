package com.example.app.terms;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Request and response bodies of {@link TermsController}. */
public final class TermsDtos {

  private TermsDtos() {}

  /**
   * @param version the current version of the terms
   * @param accepted whether the user agreed to it; when false, ask them before anything else
   * @param acceptedAt when they agreed to it
   */
  public record TermsStatusResponse(
      String version, boolean accepted, @Nullable Instant acceptedAt) {}

  /**
   * @param version the version the user read, from {@link TermsStatusResponse#version()}
   */
  public record AcceptTermsRequest(@NotBlank @Size(max = 50) String version) {}
}
