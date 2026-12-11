package com.example.app.terms;

import com.example.app.common.ConflictException;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Who agreed to which version of the terms of service and privacy policy. */
@Service
public class TermsService {

  private final TermsMapper terms;
  private final TermsProperties properties;
  private final Clock clock;

  TermsService(TermsMapper terms, TermsProperties properties, Clock clock) {
    this.terms = terms;
    this.properties = properties;
    this.clock = clock;
  }

  /** Records that the user agreed to the current version (at registration). */
  @Transactional
  public void acceptCurrent(UUID userId) {
    terms.insert(userId, properties.version(), clock.instant());
  }

  @Transactional(readOnly = true)
  TermsDtos.TermsStatusResponse status(UUID userId) {
    String current = properties.version();
    Optional<Instant> acceptedAt = terms.findAcceptedAt(userId, current);
    return new TermsDtos.TermsStatusResponse(
        current, acceptedAt.isPresent(), acceptedAt.orElse(null));
  }

  /**
   * Records that the user agreed to {@code version}, which must be the current one: the version
   * they read could have been replaced while the page was open.
   */
  @Transactional
  void accept(UUID userId, String version) {
    if (!version.equals(properties.version())) {
      throw new ConflictException("The terms were updated again. Reload the page to read them.");
    }
    terms.insert(userId, version, clock.instant());
  }
}
