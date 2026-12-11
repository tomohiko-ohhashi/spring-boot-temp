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
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Separator } from "@/components/ui/separator";
import { Skeleton } from "@/components/ui/skeleton";
import {
  type Product,
  useCart,
  useClearCart,
  useExchangeRates,
  useRemoveFromCart,
  useSetCartQuantity,
} from "@/lib/queries";
import { formatConverted, formatPrice } from "@/lib/money";
import { useHydrated } from "@/lib/use-hydrated";

const MAX_QUANTITY = 99;

/** Adds one more of the product; the cart shows it at once (optimistic update). */
export function AddToCartButton({ product }: { product: Product }) {
  const hydrated = useHydrated();
  const cart = useCart();
  const setQuantity = useSetCartQuantity();
  const inCart = cart.data?.items.find((item) => item.productId === product.id)?.quantity ?? 0;

  return (
    <Button
      size="sm"
      // Rendered on the server too: stay disabled until the browser knows the cart.
      disabled={!hydrated || cart.isPending || inCart >= MAX_QUANTITY}
      onClick={() =>
        setQuantity.mutate(
          { productId: product.id, quantity: inCart + 1, product },
          {
            onSuccess: () => toast.success(`Added ${product.name} to the cart.`),
            onError: (e) => toast.error(e.message),
          },
        )
      }
    >
      <PlusIcon data-icon="inline-start" />
      Add to cart
    </Button>
  );
}

/**
 * The cart, kept in Valkey. It outlives the page and the session but disappears on its own after
 * a week without changes. Quantity changes show at once and roll back if the server refuses.
 */
export function CartPanel() {
  const { data: cart, isPending: pending, error } = useCart();
  const setQuantity = useSetCartQuantity();
  const remove = useRemoveFromCart();
  const clear = useClearCart();
  // Quantity changes are optimistic, so only removing and emptying wait for the server.
  const busy = remove.isPending || clear.isPending;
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
            <ConvertedTotal total={cart.total} />
          </>
        )}
      </CardContent>
    </Card>
  );
}

/**
 * The total in other currencies, from rates another service gives (see ExchangeRateService). Shows
 * nothing while they load or when the service is down: the yen total is what is charged anyway.
 */
function ConvertedTotal({ total }: { total: number }) {
  const { data } = useExchangeRates();
  // Dollars first, then the rest in a stable order (the API sorts them by code).
  const rates = Object.entries(data?.rates ?? {}).sort(
    ([a], [b]) => Number(b === "USD") - Number(a === "USD") || a.localeCompare(b),
  );
  if (!data?.date || rates.length === 0) {
    return null;
  }
  return (
    <p className="text-right text-xs text-muted-foreground" data-testid="cart-converted">
      ≈ {rates.map(([currency, rate]) => formatConverted(total, currency, rate)).join(" · ")}
      <span className="block">ECB reference rates of {data.date}</span>
    </p>
  );
}
