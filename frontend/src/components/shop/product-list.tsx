import Form from "next/form";
import { SearchIcon } from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import type { Locale } from "@/i18n/config";
import { getMessages, type Messages } from "@/i18n/messages";
import { serverApi } from "@/lib/api/server";
import { formatPrice } from "@/lib/money";
import { AddToCartButton } from "./cart";

/**
 * Server-rendered product list (a Server Component): the HTML arrives with the products in it, so
 * nothing loads after the page appears. The search lives in the URL (`/shop?q=mug`): it can be
 * bookmarked, shared and undone with Back, and the form works before JavaScript loads. next/form
 * turns the submit into a client-side navigation once it has.
 */
export async function ProductList({
  locale,
  searchParams,
}: {
  locale: Locale;
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const m = getMessages(locale);
  const api = await serverApi();
  const raw = (await searchParams).q;
  const q = (Array.isArray(raw) ? raw[0] : raw)?.trim() ?? "";
  const { data: products, response } = await api.GET("/api/products", {
    params: { query: q ? { q } : {} },
  });

  if (response.status === 401) return null; // logged out: the app shell sends them to /login
  if (!products) {
    return (
      <Alert variant="destructive">
        <AlertDescription>{m.shop.loadFailed(response.status)}</AlertDescription>
      </Alert>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <SearchForm q={q} m={m} />
      {products.length === 0 ? (
        <p className="py-8 text-center text-muted-foreground">
          {q ? m.shop.noMatch(q) : m.shop.none}
        </p>
      ) : (
        <ul className="grid gap-3 sm:grid-cols-2">
          {products.map((product) => (
            <li key={product.id}>
              <Card>
                <CardHeader>
                  <CardTitle>{product.name}</CardTitle>
                  <CardDescription>{product.sku}</CardDescription>
                </CardHeader>
                <CardFooter className="justify-between">
                  <span className="font-medium tabular-nums">{formatPrice(product.price)}</span>
                  <AddToCartButton product={product} />
                </CardFooter>
              </Card>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function SearchForm({ q, m }: { q: string; m: Messages }) {
  return (
    <Form action="/shop" role="search" className="flex gap-2">
      <Input
        // A new key resets the box when the URL changes (Back, a shared link).
        key={q}
        name="q"
        type="search"
        defaultValue={q}
        aria-label={m.shop.searchLabel}
        placeholder={m.shop.searchPlaceholder}
        className="max-w-xs"
      />
      <Button type="submit" variant="outline">
        <SearchIcon data-icon="inline-start" />
        {m.shop.search}
      </Button>
    </Form>
  );
}

export function ProductListSkeleton() {
  return (
    <div className="flex flex-col gap-4">
      <Skeleton className="h-9 max-w-sm" />
      <div className="grid gap-3 sm:grid-cols-2">
        <Skeleton className="h-32" />
        <Skeleton className="h-32" />
      </div>
    </div>
  );
}
