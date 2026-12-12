import Link from "@/components/link";
import { Suspense } from "react";
import { ConfirmEmailChangeStatus } from "@/components/account/confirm-email-change-status";
import { AuthCard } from "@/components/auth/auth-card";
import { Skeleton } from "@/components/ui/skeleton";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.auth.emailChange.title);

export default async function ConfirmEmailChangePage({
  params,
}: PageProps<"/[lang]/confirm-email-change">) {
  const { m } = await pageI18n(params);
  return (
    <AuthCard
      title={m.auth.emailChange.title}
      description={m.auth.verify.checking}
      footer={
        <Link href="/login" className="underline underline-offset-4">
          {m.auth.logIn}
        </Link>
      }
    >
      <Suspense fallback={<Skeleton className="h-12" />}>
        <ConfirmEmailChangeStatus />
      </Suspense>
    </AuthCard>
  );
}
