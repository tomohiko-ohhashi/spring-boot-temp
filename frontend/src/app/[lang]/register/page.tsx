import Link from "@/components/link";
import { AuthCard } from "@/components/auth/auth-card";
import { RegisterForm } from "@/components/auth/register-form";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.auth.register.pageTitle);

export default async function RegisterPage({ params }: PageProps<"/[lang]/register">) {
  const { m } = await pageI18n(params);
  const t = m.auth.register;
  return (
    <AuthCard
      title={t.title}
      description={t.description}
      footer={
        <>
          {t.alreadyRegistered}{" "}
          <Link href="/login" className="underline underline-offset-4">
            {m.auth.logIn}
          </Link>
        </>
      }
    >
      <RegisterForm />
    </AuthCard>
  );
}
