import Link from "@/components/link";
import { Suspense } from "react";
import { VerifyEmailStatus } from "@/components/account/verify-email-status";
import { AuthCard } from "@/components/auth/auth-card";
import { Skeleton } from "@/components/ui/skeleton";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.auth.verify.title);

export default async function VerifyEmailPage({ params }: PageProps<"/[lang]/verify-email">) {
  const { m } = await pageI18n(params);
  return (
    <AuthCard
      title={m.auth.verify.title}
      description={m.auth.verify.checking}
      footer={
        <Link href="/login" className="underline underline-offset-4">
          {m.auth.logIn}
        </Link>
      }
    >
      <Suspense fallback={<Skeleton className="h-12" />}>
        <VerifyEmailStatus />
      </Suspense>
    </AuthCard>
  );
}
