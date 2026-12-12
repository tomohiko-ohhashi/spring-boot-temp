import { AdminNoticesView } from "@/components/admin/admin-notices-view";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.admin.sections.notices);

export default function AdminNoticesPage() {
  return <AdminNoticesView />;
}
