import Link from "@/components/link";
import { LegalPage } from "@/components/legal/legal-page";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.legal.terms);

export default async function TermsPage({ params }: PageProps<"/[lang]/terms">) {
  const { locale, m } = await pageI18n(params);
  return (
    <LegalPage locale={locale} title={m.legal.terms} updated="2026-12-01">
      {locale === "ja" ? <TermsJa /> : <TermsEn />}
    </LegalPage>
  );
}

function TermsEn() {
  return (
    <>
      <p>
        These terms apply to your use of the App (the &ldquo;Service&rdquo;), provided by Example
        Inc. (&ldquo;we&rdquo;). By creating an account you agree to them.
      </p>
      <h2>1. Your account</h2>
      <ul>
        <li>Give accurate information and keep your password to yourself.</li>
        <li>You are responsible for what happens under your account.</li>
        <li>You can delete your account at any time from the Account page.</li>
      </ul>
      <h2>2. Acceptable use</h2>
      <p>Do not use the Service to:</p>
      <ul>
        <li>break the law or infringe the rights of others;</li>
        <li>send spam or malware, or attack the Service or its users;</li>
        <li>access data or accounts that are not yours.</li>
      </ul>
      <h2>3. Your content</h2>
      <p>
        What you save stays yours. You let us store and process it only to run the Service for you.
      </p>
      <h2>4. Suspension and termination</h2>
      <p>
        We may suspend or close an account that breaks these terms. Where we can, we tell you first.
      </p>
      <h2>5. Disclaimer</h2>
      <p>
        The Service is provided &ldquo;as is&rdquo;. To the extent the law allows, we are not liable
        for indirect or consequential damages.
      </p>
      <h2>6. Changes</h2>
      <p>
        When these terms change, we update the date above and ask you to agree again the next time
        you use the Service.
      </p>
      <h2>7. Contact</h2>
      <p>
        Questions: support@example.com. See also our{" "}
        <Link href="/privacy" className="underline underline-offset-4">
          Privacy Policy
        </Link>
        .
      </p>
    </>
  );
}

function TermsJa() {
  return (
    <>
      <p>
        この規約は、Example 株式会社（以下「当社」）が提供する
        App（以下「本サービス」）の利用に適用されます。アカウントを作ると、この規約に同意したことになります。
      </p>
      <h2>1. アカウント</h2>
      <ul>
        <li>正しい情報を登録し、パスワードは人に教えないでください。</li>
        <li>アカウントで行われたことには、アカウントの持ち主が責任を負います。</li>
        <li>アカウントは、アカウントのページからいつでも削除できます。</li>
      </ul>
      <h2>2. 禁止すること</h2>
      <p>本サービスを使って、次のことをしないでください。</p>
      <ul>
        <li>法律に反すること、他人の権利を侵すこと</li>
        <li>迷惑メールやマルウェアを送ること、本サービスや利用者を攻撃すること</li>
        <li>自分のものではないデータやアカウントにアクセスすること</li>
      </ul>
      <h2>3. 保存した内容</h2>
      <p>
        保存した内容は利用者のものです。当社は、本サービスを提供するためだけに、それを保存し処理します。
      </p>
      <h2>4. 利用の停止と終了</h2>
      <p>
        この規約に反するアカウントは、停止または削除することがあります。できるときは、先にお知らせします。
      </p>
      <h2>5. 免責</h2>
      <p>
        本サービスは現状のまま提供します。法律が認める範囲で、当社は間接的な損害や結果として生じた損害について責任を負いません。
      </p>
      <h2>6. 変更</h2>
      <p>
        この規約を変えたときは、上の日付を更新し、次に本サービスを使うときにあらためて同意をお願いします。
      </p>
      <h2>7. お問い合わせ</h2>
      <p>
        お問い合わせ：support@example.com。
        <Link href="/privacy" className="underline underline-offset-4">
          プライバシーポリシー
        </Link>
        もご覧ください。
      </p>
    </>
  );
}
