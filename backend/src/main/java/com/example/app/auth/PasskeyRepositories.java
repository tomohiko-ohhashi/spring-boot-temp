package com.example.app.auth;

import com.example.app.auth.PasskeyMapper.Passkey;
import com.example.app.auth.PasskeyMapper.PasskeyUser;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.security.web.webauthn.api.AuthenticatorTransport;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutableCredentialRecord;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCose;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;

/**
 * Spring Security's WebAuthn storage interfaces on top of {@link PasskeyMapper}, so passkeys live
 * in this application's own tables (with foreign keys to {@code users}) instead of Spring's generic
 * ones. The WebAuthn user name is the email address, read from {@code users} every time, so it
 * follows an email change.
 */
final class PasskeyRepositories {

  private PasskeyRepositories() {}

  static final class UserEntities implements PublicKeyCredentialUserEntityRepository {

    private final PasskeyMapper passkeys;

    UserEntities(PasskeyMapper passkeys) {
      this.passkeys = passkeys;
    }

    @Override
    public @Nullable PublicKeyCredentialUserEntity findById(Bytes id) {
      return passkeys.findUserByHandle(id.getBytes()).map(UserEntities::toEntity).orElse(null);
    }

    @Override
    public @Nullable PublicKeyCredentialUserEntity findByUsername(String username) {
      return passkeys
          .findUserByEmail(username)
          .filter(user -> user.userHandle() != null)
          .map(UserEntities::toEntity)
          .orElse(null);
    }

    @Override
    public void save(PublicKeyCredentialUserEntity userEntity) {
      PasskeyUser user =
          passkeys
              .findUserByEmail(userEntity.getName())
              .orElseThrow(() -> new IllegalStateException("No user for a new passkey handle"));
      passkeys.insertUser(user.userId(), userEntity.getId().getBytes());
    }

    @Override
    public void delete(Bytes id) {
      passkeys.deleteUserByHandle(id.getBytes());
    }

    private static PublicKeyCredentialUserEntity toEntity(PasskeyUser user) {
      byte[] handle = user.userHandle();
      if (handle == null) {
        throw new IllegalStateException("User without a passkey handle");
      }
      return ImmutablePublicKeyCredentialUserEntity.builder()
          .id(new Bytes(handle))
          .name(user.email())
          .displayName(user.displayName())
          .build();
    }
  }

  static final class Credentials implements UserCredentialRepository {

    private final PasskeyMapper passkeys;

    Credentials(PasskeyMapper passkeys) {
      this.passkeys = passkeys;
    }

    @Override
    public void delete(Bytes credentialId) {
      passkeys.deleteById(credentialId.getBytes());
    }

    @Override
    public void save(CredentialRecord record) {
      PublicKeyCredentialType type = record.getCredentialType();
      Bytes attestation = record.getAttestationObject();
      Bytes clientData = record.getAttestationClientDataJSON();
      passkeys.save(
          new Passkey(
              record.getCredentialId().getBytes(),
              record.getUserEntityUserId().getBytes(),
              record.getPublicKey().getBytes(),
              record.getSignatureCount(),
              record.isUvInitialized(),
              record.isBackupEligible(),
              record.isBackupState(),
              record.getTransports().stream()
                  .map(AuthenticatorTransport::getValue)
                  .sorted()
                  .collect(Collectors.joining(",")),
              type == null ? null : type.getValue(),
              attestation == null ? null : attestation.getBytes(),
              clientData == null ? null : clientData.getBytes(),
              record.getLabel(),
              record.getCreated(),
              record.getLastUsed()));
    }

    @Override
    public @Nullable CredentialRecord findByCredentialId(Bytes credentialId) {
      return passkeys.findById(credentialId.getBytes()).map(Credentials::toRecord).orElse(null);
    }

    @Override
    public List<CredentialRecord> findByUserId(Bytes userId) {
      return passkeys.findByUserHandle(userId.getBytes()).stream()
          .map(Credentials::toRecord)
          .toList();
    }

    static CredentialRecord toRecord(Passkey passkey) {
      String type = passkey.credentialType();
      byte[] attestation = passkey.attestationObject();
      byte[] clientData = passkey.attestationClientDataJson();
      return ImmutableCredentialRecord.builder()
          .credentialId(new Bytes(passkey.credentialId()))
          .userEntityUserId(new Bytes(passkey.userHandle()))
          .publicKey(new ImmutablePublicKeyCose(passkey.publicKey()))
          .signatureCount(passkey.signatureCount())
          .uvInitialized(passkey.uvInitialized())
          .backupEligible(passkey.backupEligible())
          .backupState(passkey.backupState())
          .transports(transports(passkey.transports()))
          .credentialType(type == null ? null : PublicKeyCredentialType.valueOf(type))
          .attestationObject(attestation == null ? null : new Bytes(attestation))
          .attestationClientDataJSON(clientData == null ? null : new Bytes(clientData))
          .label(passkey.label())
          .created(passkey.createdAt())
          .lastUsed(passkey.lastUsedAt())
          .build();
    }

    private static Set<AuthenticatorTransport> transports(String text) {
      return Arrays.stream(text.split(","))
          .filter(value -> !value.isEmpty())
          .map(AuthenticatorTransport::valueOf)
          .collect(Collectors.toUnmodifiableSet());
    }
  }
}
