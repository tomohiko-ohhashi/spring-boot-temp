import type { Metadata } from "next";
import Link from "next/link";
import { LegalPage } from "@/components/legal/legal-page";

export const metadata: Metadata = { title: "Privacy Policy" };

export default function PrivacyPage() {
  return (
    <LegalPage title="Privacy Policy" updated="December 1, 2026">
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
        We use one session cookie to keep you logged in and one to protect forms (CSRF). No
        advertising or tracking cookies.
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
    </LegalPage>
  );
}
