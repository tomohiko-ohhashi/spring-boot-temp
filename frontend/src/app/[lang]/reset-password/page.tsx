import Link from "@/components/link";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/components/account/reset-password-form";
import { AuthCard } from "@/components/auth/auth-card";
import { Skeleton } from "@/components/ui/skeleton";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.auth.reset.title);

export default async function ResetPasswordPage({ params }: PageProps<"/[lang]/reset-password">) {
  const { m } = await pageI18n(params);
  return (
    <AuthCard
      title={m.auth.reset.title}
      description={m.auth.reset.description}
      footer={
        <Link href="/login" className="underline underline-offset-4">
          {m.auth.forgot.backToLogIn}
        </Link>
      }
    >
      {/* The token comes from the URL, which is only known in the browser. */}
      <Suspense fallback={<Skeleton className="h-40" />}>
        <ResetPasswordForm />
      </Suspense>
    </AuthCard>
  );
}
