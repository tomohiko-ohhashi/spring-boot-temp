"use client";

import { useState, type ComponentProps } from "react";
import { EyeIcon, EyeOffIcon } from "lucide-react";
import { Input } from "@/components/ui/input";
import { useI18n } from "@/i18n/provider";

/**
 * A password box with an eye button that shows what was typed. The button is type="button", so it
 * never submits the form.
 */
export function PasswordInput(props: Omit<ComponentProps<typeof Input>, "type">) {
  const { m } = useI18n();
  const [visible, setVisible] = useState(false);
  return (
    <div className="relative">
      <Input {...props} type={visible ? "text" : "password"} className="pr-9" />
      <button
        type="button"
        aria-label={visible ? m.auth.hidePassword : m.auth.showPassword}
        aria-pressed={visible}
        onClick={() => setVisible(!visible)}
        className="absolute inset-y-0 right-0 flex w-9 items-center justify-center text-muted-foreground hover:text-foreground"
      >
        {visible ? <EyeOffIcon className="size-4" /> : <EyeIcon className="size-4" />}
      </button>
    </div>
  );
}
