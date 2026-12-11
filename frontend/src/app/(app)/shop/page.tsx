import type { Metadata } from "next";
import { Suspense } from "react";
import { CartPanel } from "@/components/shop/cart";
import { ProductList, ProductListSkeleton } from "@/components/shop/product-list";

export const metadata: Metadata = { title: "Shop" };

/**
 * Products are rendered on the server and stream in behind the skeleton; the cart is a client
 * component that reads Valkey through the API.
 */
export default function ShopPage({ searchParams }: PageProps<"/shop">) {
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">Shop</h1>
      <div className="grid gap-6 md:grid-cols-[1fr_20rem] md:items-start">
        <section aria-label="Products">
          <Suspense fallback={<ProductListSkeleton />}>
            <ProductList searchParams={searchParams} />
          </Suspense>
        </section>
        <CartPanel />
      </div>
    </div>
  );
}
