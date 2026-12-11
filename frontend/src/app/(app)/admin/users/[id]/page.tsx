import type { Metadata } from "next";
import { Suspense } from "react";
import { AdminUserDetail } from "@/components/admin/admin-user-detail";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "User" };

// The id is read on the client (useParams), so the page shell stays prerendered.
export default function AdminUserPage() {
  return (
    <Suspense fallback={<Skeleton className="h-64" />}>
      <AdminUserDetail />
    </Suspense>
  );
}
