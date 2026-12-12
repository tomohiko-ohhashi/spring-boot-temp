import Link from "@/components/link";
import { AuthCard } from "@/components/auth/auth-card";
import { LoginForm } from "@/components/auth/login-form";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.auth.login.title);

export default async function LoginPage({ params }: PageProps<"/[lang]/login">) {
  const { m } = await pageI18n(params);
  const t = m.auth.login;
  return (
    <AuthCard
      title={t.title}
      description={t.demo}
      footer={
        <>
          {t.noAccount}{" "}
          <Link href="/register" className="underline underline-offset-4">
            {t.createOne}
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
          {t.forgot}
        </Link>
      </p>
    </AuthCard>
  );
}
