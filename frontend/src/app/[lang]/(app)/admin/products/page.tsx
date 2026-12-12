import { AdminProductsView } from "@/components/admin/admin-products-view";
import { titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.admin.sections.products);

export default function AdminProductsPage() {
  return <AdminProductsView />;
}
