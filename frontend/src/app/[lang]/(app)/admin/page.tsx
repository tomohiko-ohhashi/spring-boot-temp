import { AdminUsersView } from "@/components/admin/admin-users-view";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.shell.nav.admin);

export default function AdminPage() {
  return <AdminUsersView />;
}
