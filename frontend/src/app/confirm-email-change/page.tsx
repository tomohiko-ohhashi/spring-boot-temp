import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { ConfirmEmailChangeStatus } from "@/components/account/confirm-email-change-status";
import { AuthCard } from "@/components/auth/auth-card";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Confirm new email address" };

export default function ConfirmEmailChangePage() {
  return (
    <AuthCard
      title="Confirm new email address"
      description="Checking the link from your email."
      footer={
        <Link href="/login" className="underline underline-offset-4">
          Log in
        </Link>
      }
    >
      <Suspense fallback={<Skeleton className="h-12" />}>
        <ConfirmEmailChangeStatus />
      </Suspense>
    </AuthCard>
  );
}
