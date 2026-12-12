/**
 * Asks the browser to offer saving (or updating) a password after the API accepted it.
 *
 * The forms here never really submit: they call the API with fetch and then move on with client
 * navigation, so a browser has to guess that a login happened. Chrome and Edge sometimes miss it.
 * The Credential Management API says so explicitly. Browsers without it (Firefox, Safari) keep
 * relying on the form's autocomplete attributes, and a refusal never affects the login itself.
 */
export function offerToSavePassword(email: string, password: string, name?: string): void {
  const PasswordCredential = (window as WindowWithPasswordCredential).PasswordCredential;
  if (!PasswordCredential || !navigator.credentials) return;
  navigator.credentials
    .store(new PasswordCredential({ id: email, password, name }))
    .catch(() => undefined);
}

// lib.dom does not declare PasswordCredential (it is Chromium-only).
type WindowWithPasswordCredential = Window & {
  PasswordCredential?: new (data: { id: string; password: string; name?: string }) => Credential;
};
