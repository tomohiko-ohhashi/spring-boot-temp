import { AccountPage } from "@/components/account/account-page";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.account.title);

export default function Page() {
  return <AccountPage />;
}
