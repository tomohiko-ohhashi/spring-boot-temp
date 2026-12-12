package com.example.app.auth;

/** What a one-time email link is for ({@code email_tokens.purpose}). */
enum EmailTokenPurpose {
  VERIFY_EMAIL,
  RESET_PASSWORD,
  /** Confirms a new address before it replaces the old one; the row carries the new address. */
  CHANGE_EMAIL
}
