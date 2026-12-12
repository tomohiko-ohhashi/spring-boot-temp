import { AdminAuditView } from "@/components/admin/admin-audit-view";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.admin.sections.audit);

export default function AdminAuditPage() {
  return <AdminAuditView />;
}
