import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { VerifyEmailStatus } from "@/components/account/verify-email-status";
import { AuthCard } from "@/components/auth/auth-card";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Confirm email address" };

export default function VerifyEmailPage() {
  return (
    <AuthCard
      title="Confirm email address"
      description="Checking the link from your email."
      footer={
        <Link href="/login" className="underline underline-offset-4">
          Log in
        </Link>
      }
    >
      <Suspense fallback={<Skeleton className="h-12" />}>
        <VerifyEmailStatus />
      </Suspense>
    </AuthCard>
  );
}
