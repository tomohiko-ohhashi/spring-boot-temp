import { Suspense } from "react";
import { CartPanel } from "@/components/shop/cart";
import { ProductList, ProductListSkeleton } from "@/components/shop/product-list";
import { pageI18n, titleFrom } from "@/i18n/server";

export const generateMetadata = titleFrom((m) => m.shell.nav.shop);

/**
 * Products are rendered on the server and stream in behind the skeleton; the cart is a client
 * component that reads Valkey through the API.
 */
export default async function ShopPage({ params, searchParams }: PageProps<"/[lang]/shop">) {
  const { locale, m } = await pageI18n(params);
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">{m.shell.nav.shop}</h1>
      <div className="grid gap-6 md:grid-cols-[1fr_20rem] md:items-start">
        <section aria-label={m.shop.products}>
          <Suspense fallback={<ProductListSkeleton />}>
            <ProductList locale={locale} searchParams={searchParams} />
          </Suspense>
        </section>
        <CartPanel />
      </div>
    </div>
  );
}
