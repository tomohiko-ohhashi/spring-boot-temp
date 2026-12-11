import type { Metadata } from "next";
import Link from "next/link";
import { AuthCard } from "@/components/auth/auth-card";
import { LoginForm } from "@/components/auth/login-form";

export const metadata: Metadata = { title: "Log in" };

export default function LoginPage() {
  return (
    <AuthCard
      title="Log in"
      description="Demo: user@example.com / user-password"
      footer={
        <>
          No account?{" "}
          <Link href="/register" className="underline underline-offset-4">
            Create one
          </Link>
        </>
      }
    >
      <LoginForm />
      <p className="mt-4 text-center text-sm">
        <Link
          href="/forgot-password"
          className="text-muted-foreground underline underline-offset-4"
        >
          Forgot your password?
        </Link>
      </p>
    </AuthCard>
  );
}
