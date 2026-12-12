"use client";

import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Field, FieldDescription, FieldGroup, FieldLabel } from "@/components/ui/field";
import { isLocale, localeNames, locales } from "@/i18n/config";
import { switchLocale } from "@/i18n/switch-locale";
import { useI18n } from "@/i18n/provider";
import {
  type User,
  useChangePassword,
  useDeleteAccount,
  useRequestEmailChange,
  useRequestPasswordReset,
  useUpdateLocale,
  useUpdateProfile,
} from "@/lib/queries";
import { useAppRouter } from "@/lib/use-app-router";
import { offerToSavePassword } from "@/lib/save-password";
import { asError, GeneralError, Section, TextField } from "./account-parts";
import { DevicesCard } from "./devices-card";
import { MfaCard } from "./mfa-card";
import { PasskeysCard } from "./passkeys-card";
import { PushCard } from "./push-card";
import { SocialCard } from "./social-card";

/** The account page: one card per thing the user can change about themselves. */
export function AccountSettings({ user }: { user: User }) {
  const { m } = useI18n();
  return (
    <div className="flex max-w-xl flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">{m.account.title}</h1>
      <ProfileCard user={user} />
      <LanguageCard user={user} />
      <PasswordCard user={user} />
      <SocialCard />
      <PasskeysCard />
      <MfaCard />
      <DevicesCard />
      <PushCard userId={user.id} />
      <EmailCard user={user} />
      <DeleteCard />
    </div>
  );
}

function ProfileCard({ user }: { user: User }) {
  const { m } = useI18n();
  const t = m.account.profile;
  const update = useUpdateProfile();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const displayName = String(new FormData(event.currentTarget).get("displayName"));
    try {
      await update.mutateAsync({ displayName });
      toast.success(t.saved);
    } catch (e) {
      setError(asError(e, m.account.somethingWrong));
    }
  }

  return (
    <Section title={t.title}>
      <form onSubmit={onSubmit} noValidate aria-label={t.title}>
        <FieldGroup>
          <GeneralError error={error} />
          <TextField
            name="displayName"
            label={t.displayName}
            defaultValue={user.displayName}
            autoComplete="name"
            error={error}
          />
          <Button type="submit" className="self-start" disabled={update.isPending}>
            {update.isPending ? m.common.saving : m.common.save}
          </Button>
        </FieldGroup>
      </form>
    </Section>
  );
}

/**
 * The language of the app and of the emails. Saved on the account (users.locale), so it follows
 * the user to other devices; the page reloads in the new language.
 */
function LanguageCard({ user }: { user: User }) {
  const { m, locale } = useI18n();
  const t = m.account.language;
  const update = useUpdateLocale();
  const id = useId();

  function onChange(value: string) {
    if (!isLocale(value) || value === locale) return;
    update.mutate(
      { locale: value },
      {
        onSuccess: () => switchLocale(value),
        onError: (e) => toast.error(e.message),
      },
    );
  }

  return (
    <Section title={t.title}>
      <Field>
        <FieldLabel htmlFor={id}>{t.label}</FieldLabel>
        <select
          id={id}
          value={user.locale}
          disabled={update.isPending}
          onChange={(e) => onChange(e.currentTarget.value)}
          className="h-8 w-full max-w-60 rounded-lg border border-input bg-transparent px-2.5 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50 md:text-sm dark:bg-input/30"
        >
          {locales.map((value) => (
            <option key={value} value={value}>
              {localeNames[value]}
            </option>
          ))}
        </select>
        <FieldDescription>{t.description}</FieldDescription>
      </Field>
    </Section>
  );
}

function PasswordCard({ user }: { user: User }) {
  return user.hasPassword ? <ChangePasswordCard user={user} /> : <SetPasswordCard user={user} />;
}

/**
 * An account made with a social login has no password. It sets one through the same emailed link
 * as a forgotten password; the settings that ask for the password need one first.
 */
function SetPasswordCard({ user }: { user: User }) {
  const { m } = useI18n();
  const t = m.account.password;
  const send = useRequestPasswordReset();
  return (
    <Section title={t.title} description={t.none}>
      {send.isSuccess ? (
        <p className="text-sm" role="status">
          {t.sent(user.email)}
        </p>
      ) : (
        <Button
          variant="outline"
          className="self-start"
          disabled={send.isPending}
          onClick={() => send.mutate(user.email, { onError: (e) => toast.error(e.message) })}
        >
          {send.isPending ? t.sending : t.sendLink}
        </Button>
      )}
    </Section>
  );
}

function ChangePasswordCard({ user }: { user: User }) {
  const { m } = useI18n();
  const t = m.account.password;
  const change = useChangePassword();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = event.currentTarget;
    const data = new FormData(form);
    const newPassword = String(data.get("newPassword"));
    try {
      await change.mutateAsync({
        currentPassword: String(data.get("currentPassword")),
        newPassword,
      });
      offerToSavePassword(user.email, newPassword, user.displayName);
      form.reset();
      toast.success(t.changed);
    } catch (e) {
      setError(asError(e, m.account.somethingWrong));
    }
  }

  return (
    <Section title={t.title} description={t.description}>
      <form onSubmit={onSubmit} noValidate aria-label={t.title}>
        {/* Tells password managers whose password this is, so they update the saved one. */}
        <input
          type="email"
          name="username"
          autoComplete="username"
          value={user.email}
          readOnly
          hidden
        />
        <FieldGroup>
          <GeneralError error={error} />
          <TextField
            name="currentPassword"
            label={m.account.currentPassword}
            type="password"
            autoComplete="current-password"
            error={error}
          />
          <TextField
            name="newPassword"
            label={t.newPassword}
            type="password"
            autoComplete="new-password"
            hint={t.hint}
            error={error}
          />
          <Button type="submit" className="self-start" disabled={change.isPending}>
            {change.isPending ? m.common.saving : t.submit}
          </Button>
        </FieldGroup>
      </form>
    </Section>
  );
}

function EmailCard({ user }: { user: User }) {
  const { m } = useI18n();
  const t = m.account.email;
  const request = useRequestEmailChange();
  const [error, setError] = useState<Error>();
  const [sentTo, setSentTo] = useState<string>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const form = event.currentTarget;
    const data = new FormData(form);
    const newEmail = String(data.get("newEmail"));
    try {
      await request.mutateAsync({
        newEmail,
        currentPassword: String(data.get("currentPassword")),
      });
      form.reset();
      setSentTo(newEmail);
    } catch (e) {
      setError(asError(e, m.account.somethingWrong));
    }
  }

  return (
    <Section title={t.title} description={t.description(user.email)}>
      <form onSubmit={onSubmit} noValidate aria-label={t.title}>
        <FieldGroup>
          {sentTo && (
            <Alert>
              <AlertDescription>{t.sent(sentTo)}</AlertDescription>
            </Alert>
          )}
          <GeneralError error={error} />
          <TextField
            name="newEmail"
            label={t.newEmail}
            type="email"
            autoComplete="email"
            error={error}
          />
          <TextField
            name="currentPassword"
            label={m.account.currentPassword}
            type="password"
            autoComplete="current-password"
            error={error}
          />
          <Button type="submit" className="self-start" disabled={request.isPending}>
            {request.isPending ? t.sending : t.submit}
          </Button>
        </FieldGroup>
      </form>
    </Section>
  );
}

function DeleteCard() {
  const { m } = useI18n();
  const t = m.account.remove;
  const router = useAppRouter();
  const remove = useDeleteAccount();
  const [error, setError] = useState<Error>();

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(undefined);
    const currentPassword = String(new FormData(event.currentTarget).get("currentPassword"));
    try {
      await remove.mutateAsync({ currentPassword });
      toast.success(t.deleted);
      router.replace("/");
    } catch (e) {
      setError(asError(e, m.account.somethingWrong));
    }
  }

  return (
    <Section title={t.title} description={t.description}>
      <AlertDialog onOpenChange={() => setError(undefined)}>
        <AlertDialogTrigger render={<Button variant="destructive" className="self-start" />}>
          {t.title}
        </AlertDialogTrigger>
        <AlertDialogContent>
          <form onSubmit={onSubmit} noValidate className="flex flex-col gap-4">
            <AlertDialogHeader>
              <AlertDialogTitle>{t.dialogTitle}</AlertDialogTitle>
              <AlertDialogDescription>{t.dialogText}</AlertDialogDescription>
            </AlertDialogHeader>
            <FieldGroup>
              <GeneralError error={error} />
              <TextField
                name="currentPassword"
                label={m.auth.password}
                type="password"
                autoComplete="current-password"
                error={error}
              />
            </FieldGroup>
            <AlertDialogFooter>
              <AlertDialogCancel>{m.common.cancel}</AlertDialogCancel>
              <Button type="submit" variant="destructive" disabled={remove.isPending}>
                {remove.isPending ? t.deleting : t.submit}
              </Button>
            </AlertDialogFooter>
          </form>
        </AlertDialogContent>
      </AlertDialog>
    </Section>
  );
}
