import Link from "@/components/link";
import { ForgotPasswordForm } from "@/components/account/forgot-password-form";
import { AuthCard } from "@/components/auth/auth-card";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.auth.forgot.title);

export default async function ForgotPasswordPage({ params }: PageProps<"/[lang]/forgot-password">) {
  const { m } = await pageI18n(params);
  const t = m.auth.forgot;
  return (
    <AuthCard
      title={t.title}
      description={t.description}
      footer={
        <Link href="/login" className="underline underline-offset-4">
          {t.backToLogIn}
        </Link>
      }
    >
      <ForgotPasswordForm />
    </AuthCard>
  );
}
