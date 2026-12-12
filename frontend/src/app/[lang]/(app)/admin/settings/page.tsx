import { AdminSettingsView } from "@/components/admin/admin-settings-view";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.admin.sections.settings);

export default function AdminSettingsPage() {
  return <AdminSettingsView />;
}
