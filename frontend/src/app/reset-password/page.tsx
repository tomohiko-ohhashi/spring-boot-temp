import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/components/account/reset-password-form";
import { AuthCard } from "@/components/auth/auth-card";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Choose a new password" };

export default function ResetPasswordPage() {
  return (
    <AuthCard
      title="Choose a new password"
      description="You will be logged out on every device."
      footer={
        <Link href="/login" className="underline underline-offset-4">
          Back to log in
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
