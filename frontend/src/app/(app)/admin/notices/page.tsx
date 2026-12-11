import type { Metadata } from "next";
import { AdminNoticesView } from "@/components/admin/admin-notices-view";

export const metadata: Metadata = { title: "Notices" };

export default function AdminNoticesPage() {
  return <AdminNoticesView />;
}
