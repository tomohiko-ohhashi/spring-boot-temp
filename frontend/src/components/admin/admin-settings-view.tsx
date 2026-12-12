"use client";

import { RotateCcwIcon } from "lucide-react";
import { useId, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Field, FieldDescription, FieldError, FieldLabel } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiError } from "@/lib/api/problem";
import {
  type AdminSetting,
  useAdminSettings,
  useChangeSetting,
  useResetSetting,
} from "@/lib/queries";
import type { Messages } from "@/i18n/messages";
import { useI18n } from "@/i18n/provider";

/**
 * Settings admins change while the app runs. Each one saves on its own, with the version it was
 * shown at, so two admins cannot silently overwrite each other.
 */
export function AdminSettingsView() {
  const { m } = useI18n();
  const t = m.admin.settings;
  const settings = useAdminSettings();

  if (settings.isError) {
    const forbidden = settings.error instanceof ApiError && settings.error.status === 403;
    return (
      <Alert variant="destructive">
        <AlertDescription>{forbidden ? t.forbidden : settings.error.message}</AlertDescription>
      </Alert>
    );
  }

  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight">{m.admin.sections.settings}</h1>
        <p className="text-sm text-muted-foreground">{t.text}</p>
      </div>
      {settings.isPending ? (
        <Skeleton className="h-64" />
      ) : (
        settings.data.map((setting) => (
          // A new version remounts the form, so it shows what was saved.
          <SettingForm key={`${setting.key}:${setting.version ?? "default"}`} setting={setting} />
        ))
      )}
    </div>
  );
}

function SettingForm({ setting }: { setting: AdminSetting }) {
  const id = useId();
  const { m, format } = useI18n();
  const t = m.admin.settings;
  const change = useChangeSetting();
  const reset = useResetSetting();
  const error = change.error ?? reset.error ?? undefined;
  const fieldError = error instanceof ApiError ? error.fieldError("value") : undefined;
  const atDefault = setting.version === null;

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const value =
      setting.type === "BOOLEAN" ? String(form.get("value") === "on") : String(form.get("value"));
    reset.reset();
    change.mutate(
      { key: setting.key, value, version: setting.version },
      { onSuccess: () => toast.success(t.saved(setting.key)) },
    );
  }

  function backToDefault() {
    if (setting.version === null) return;
    change.reset();
    reset.mutate(
      { key: setting.key, version: setting.version },
      { onSuccess: () => toast.success(t.backToDefaultDone(setting.key)) },
    );
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex flex-wrap items-center gap-2 font-mono text-base">
          {setting.key}
          <Badge variant={atDefault ? "outline" : "secondary"}>
            {atDefault ? t.default : t.changed}
          </Badge>
        </CardTitle>
        <CardDescription>{t.descriptions[setting.key] ?? setting.description}</CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} noValidate aria-label={setting.key} className="flex flex-col gap-3">
          <Field data-invalid={!!fieldError}>
            {setting.type === "BOOLEAN" ? (
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" name="value" defaultChecked={setting.value === "true"} />
                {t.on}
              </label>
            ) : (
              <>
                <FieldLabel htmlFor={id}>{t.value}</FieldLabel>
                <Input
                  id={id}
                  name="value"
                  type={setting.type === "INTEGER" ? "number" : "text"}
                  min={setting.min ?? undefined}
                  max={setting.max ?? undefined}
                  maxLength={setting.maxLength ?? undefined}
                  defaultValue={setting.value}
                  aria-invalid={!!fieldError}
                  className={setting.type === "INTEGER" ? "w-32" : undefined}
                />
              </>
            )}
            {fieldError ? (
              <FieldError>{fieldError}</FieldError>
            ) : (
              <FieldDescription>
                {t.defaultIs(describe(setting, setting.defaultValue, m))}
                {setting.type === "INTEGER" &&
                  setting.min != null &&
                  setting.max != null &&
                  t.range(setting.min, setting.max)}
                {setting.updatedAt &&
                  t.changedAt(format.dateTime(setting.updatedAt), setting.updatedBy ?? undefined)}
              </FieldDescription>
            )}
          </Field>
          {error && !fieldError && (
            <Alert variant="destructive">
              <AlertDescription>{error.message}</AlertDescription>
            </Alert>
          )}
          <div className="flex gap-2">
            <Button type="submit" disabled={change.isPending}>
              {m.common.save}
            </Button>
            {!atDefault && (
              <Button
                type="button"
                variant="outline"
                disabled={reset.isPending}
                onClick={backToDefault}
              >
                <RotateCcwIcon />
                {t.backToDefault}
              </Button>
            )}
          </div>
        </form>
      </CardContent>
    </Card>
  );
}

function describe(setting: AdminSetting, value: string, m: Messages): string {
  const t = m.admin.settings;
  if (setting.type === "BOOLEAN") return value === "true" ? t.valueOn : t.valueOff;
  if (setting.type === "TEXT") return value === "" ? t.empty : `“${value}”`;
  return value;
}
