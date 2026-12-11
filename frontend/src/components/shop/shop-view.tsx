"use client";

import { toast } from "sonner";
import { MinusIcon, PlusIcon, ShoppingCartIcon, Trash2Icon } from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import {
  Card,
  CardAction,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Separator } from "@/components/ui/separator";
import { Skeleton } from "@/components/ui/skeleton";
import {
  type Cart,
  useCart,
  useClearCart,
  useProducts,
  useRemoveFromCart,
  useSetCartQuantity,
} from "@/lib/queries";

/** Prices are integers in the currency's smallest unit (see V5__create_products.sql). */
const CURRENCY = "JPY";
const MAX_QUANTITY = 99;

const priceFormat = new Intl.NumberFormat(undefined, { style: "currency", currency: CURRENCY });

export function formatPrice(amount: number) {
  return priceFormat.format(amount);
}

/**
 * Products from PostgreSQL and a cart kept in Valkey. The cart outlives the page and the session
 * but disappears on its own after a week without changes.
 */
export function ShopView() {
  const products = useProducts();
  const cart = useCart();
  const setQuantity = useSetCartQuantity();

  const quantityInCart = (productId: string) =>
    cart.data?.items.find((item) => item.productId === productId)?.quantity ?? 0;

  const add = (productId: string, name: string) => {
    const quantity = Math.min(quantityInCart(productId) + 1, MAX_QUANTITY);
    setQuantity.mutate(
      { productId, quantity },
      {
        onSuccess: () => toast.success(`Added ${name} to the cart.`),
        onError: (e) => toast.error(e.message),
      },
    );
  };

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-semibold tracking-tight">Shop</h1>

      <div className="grid gap-6 md:grid-cols-[1fr_20rem] md:items-start">
        <section aria-label="Products">
          {products.isPending ? (
            <div className="grid gap-3 sm:grid-cols-2">
              <Skeleton className="h-32" />
              <Skeleton className="h-32" />
            </div>
          ) : products.isError ? (
            <Alert variant="destructive">
              <AlertDescription>Could not load products: {products.error.message}</AlertDescription>
            </Alert>
          ) : products.data.length === 0 ? (
            <p className="py-8 text-center text-muted-foreground">No products yet.</p>
          ) : (
            <ul className="grid gap-3 sm:grid-cols-2">
              {products.data.map((product) => (
                <li key={product.id}>
                  <Card>
                    <CardHeader>
                      <CardTitle>{product.name}</CardTitle>
                      <CardDescription>{product.sku}</CardDescription>
                    </CardHeader>
                    <CardFooter className="justify-between">
                      <span className="font-medium tabular-nums">{formatPrice(product.price)}</span>
                      <Button
                        size="sm"
                        disabled={setQuantity.isPending}
                        onClick={() => add(product.id, product.name)}
                      >
                        <PlusIcon data-icon="inline-start" />
                        Add to cart
                      </Button>
                    </CardFooter>
                  </Card>
                </li>
              ))}
            </ul>
          )}
        </section>

        <CartPanel cart={cart.data} pending={cart.isPending} error={cart.error} />
      </div>
    </div>
  );
}

function CartPanel({
  cart,
  pending,
  error,
}: {
  cart: Cart | undefined;
  pending: boolean;
  error: Error | null;
}) {
  const setQuantity = useSetCartQuantity();
  const remove = useRemoveFromCart();
  const clear = useClearCart();
  const busy = setQuantity.isPending || remove.isPending || clear.isPending;
  const onError = (e: Error) => toast.error(e.message);

  return (
    <Card aria-label="Cart">
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <ShoppingCartIcon className="size-4" aria-hidden />
          Cart
        </CardTitle>
        {cart?.expiresAt && (
          <CardDescription>
            Kept until {new Date(cart.expiresAt).toLocaleDateString()} if left untouched
          </CardDescription>
        )}
        {cart && cart.items.length > 0 && (
          <CardAction>
            <Button
              variant="ghost"
              size="sm"
              disabled={busy}
              onClick={() => clear.mutate(undefined, { onError })}
            >
              Empty
            </Button>
          </CardAction>
        )}
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        {pending ? (
          <Skeleton className="h-24" />
        ) : error ? (
          <Alert variant="destructive">
            <AlertDescription>Could not load the cart: {error.message}</AlertDescription>
          </Alert>
        ) : !cart || cart.items.length === 0 ? (
          <p className="text-sm text-muted-foreground">Your cart is empty.</p>
        ) : (
          <>
            <ul className="flex flex-col gap-3">
              {cart.items.map((item) => (
                <li key={item.productId} className="flex flex-col gap-1">
                  <div className="flex items-baseline justify-between gap-2 text-sm">
                    <span className="font-medium">{item.name}</span>
                    <span className="tabular-nums">{formatPrice(item.subtotal)}</span>
                  </div>
                  <div className="flex items-center gap-1">
                    <Button
                      variant="outline"
                      size="icon-xs"
                      aria-label={`One less ${item.name}`}
                      disabled={busy || item.quantity <= 1}
                      onClick={() =>
                        setQuantity.mutate(
                          { productId: item.productId, quantity: item.quantity - 1 },
                          { onError },
                        )
                      }
                    >
                      <MinusIcon />
                    </Button>
                    <span className="w-8 text-center text-sm tabular-nums" aria-label="Quantity">
                      {item.quantity}
                    </span>
                    <Button
                      variant="outline"
                      size="icon-xs"
                      aria-label={`One more ${item.name}`}
                      disabled={busy || item.quantity >= MAX_QUANTITY}
                      onClick={() =>
                        setQuantity.mutate(
                          { productId: item.productId, quantity: item.quantity + 1 },
                          { onError },
                        )
                      }
                    >
                      <PlusIcon />
                    </Button>
                    <span className="ml-1 text-xs text-muted-foreground">
                      × {formatPrice(item.unitPrice)}
                    </span>
                    <Button
                      variant="ghost"
                      size="icon-xs"
                      className="ml-auto"
                      aria-label={`Remove ${item.name}`}
                      disabled={busy}
                      onClick={() => remove.mutate(item.productId, { onError })}
                    >
                      <Trash2Icon />
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
            <Separator />
            <div className="flex items-baseline justify-between font-medium">
              <span>
                Total ({cart.itemCount} {cart.itemCount === 1 ? "item" : "items"})
              </span>
              <span className="tabular-nums" data-testid="cart-total">
                {formatPrice(cart.total)}
              </span>
            </div>
          </>
        )}
      </CardContent>
    </Card>
  );
}
