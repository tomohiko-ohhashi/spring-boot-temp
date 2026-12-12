import Link from "@/components/link";
import { LegalPage } from "@/components/legal/legal-page";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.legal.privacy);

export default async function PrivacyPage({ params }: PageProps<"/[lang]/privacy">) {
  const { locale, m } = await pageI18n(params);
  return (
    <LegalPage locale={locale} title={m.legal.privacy} updated="2026-12-01">
      {locale === "ja" ? <PrivacyJa /> : <PrivacyEn />}
    </LegalPage>
  );
}

function PrivacyEn() {
  return (
    <>
      <p>This policy explains what personal data the App collects and how it is used.</p>
      <h2>1. What we collect</h2>
      <ul>
        <li>Account details: your name, email address and a hash of your password.</li>
        <li>What you save in the App, such as notes and your cart.</li>
        <li>
          Security data: the devices you log in from (browser, IP address), failed logins, and your
          two-factor and passkey settings.
        </li>
        <li>When you agreed to these documents, and to which version.</li>
      </ul>
      <h2>2. How we use it</h2>
      <ul>
        <li>To run the Service and keep your account secure.</li>
        <li>To send emails you need, such as address confirmation and password resets.</li>
      </ul>
      <h2>3. Sharing</h2>
      <p>
        We do not sell your data. We share it only with the providers that host the Service and send
        its emails, and when the law requires it.
      </p>
      <h2>4. Cookies</h2>
      <p>
        We use one session cookie to keep you logged in, one to protect forms (CSRF) and one that
        remembers your language. No advertising or tracking cookies.
      </p>
      <h2>5. Keeping and deleting data</h2>
      <p>
        Your data is kept while you have an account. Deleting the account removes it; backups that
        still hold it expire on their own schedule.
      </p>
      <h2>6. Your rights</h2>
      <p>
        You can see and change your details on the Account page, and ask us about your data at
        support@example.com.
      </p>
      <h2>7. Changes</h2>
      <p>
        When this policy changes, we update the date above and ask you to agree again. See also our{" "}
        <Link href="/terms" className="underline underline-offset-4">
          Terms of Service
        </Link>
        .
      </p>
    </>
  );
}

function PrivacyJa() {
  return (
    <>
      <p>このポリシーは、App が集める個人のデータと、その使い方を説明します。</p>
      <h2>1. 集めるもの</h2>
      <ul>
        <li>アカウントの情報：名前、メールアドレス、パスワードのハッシュ。</li>
        <li>App に保存したもの（メモやカートなど）。</li>
        <li>
          安全のための情報：ログインした端末（ブラウザ・IP
          アドレス）、失敗したログイン、2段階認証とパスキーの設定。
        </li>
        <li>これらの文書に同意した日時と、その版。</li>
      </ul>
      <h2>2. 使いみち</h2>
      <ul>
        <li>本サービスを動かし、アカウントを安全に保つため。</li>
        <li>メールアドレスの確認やパスワードの再設定など、必要なメールを送るため。</li>
      </ul>
      <h2>3. 第三者への提供</h2>
      <p>
        データを売ることはありません。本サービスを動かす事業者とメールを送る事業者、そして法律で求められたときにだけ提供します。
      </p>
      <h2>4. Cookie</h2>
      <p>
        ログインを保つ Cookie、フォームを守る Cookie（CSRF）、表示する言語の Cookie
        を使います。広告や追跡のための Cookie は使いません。
      </p>
      <h2>5. 保存する期間と削除</h2>
      <p>
        データはアカウントがある間保存します。アカウントを削除すると消えます。データが残っているバックアップは、それぞれの期限で消えます。
      </p>
      <h2>6. あなたの権利</h2>
      <p>
        自分の情報はアカウントのページで見たり変えたりでき、データについては support@example.com
        に問い合わせられます。
      </p>
      <h2>7. 変更</h2>
      <p>
        このポリシーを変えたときは、上の日付を更新し、あらためて同意をお願いします。
        <Link href="/terms" className="underline underline-offset-4">
          利用規約
        </Link>
        もご覧ください。
      </p>
    </>
  );
}
