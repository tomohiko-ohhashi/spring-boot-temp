import type { Metadata } from "next";
import { AdminProductsView } from "@/components/admin/admin-products-view";

export const metadata: Metadata = { title: "Products" };

export default function AdminProductsPage() {
  return <AdminProductsView />;
}
