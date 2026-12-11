import type { Metadata } from "next";
import Link from "next/link";
import { LegalPage } from "@/components/legal/legal-page";

export const metadata: Metadata = { title: "Terms of Service" };

export default function TermsPage() {
  return (
    <LegalPage title="Terms of Service" updated="December 1, 2026">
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
    </LegalPage>
  );
}
