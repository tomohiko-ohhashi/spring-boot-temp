import type { components } from "./api/schema";

type Cart = components["schemas"]["CartResponse"];

/** What the cart needs to show a product before the server answers. */
export type CartProduct = { sku: string; name: string; price: number };

/**
 * The cart as it will look once the quantity is saved, for an optimistic update. A product not in
 * the cart yet is added at the end, as the server does.
 */
export function withQuantity(
  cart: Cart,
  productId: string,
  quantity: number,
  product?: CartProduct,
): Cart {
  const exists = cart.items.some((item) => item.productId === productId);
  const items = exists
    ? cart.items.map((item) =>
        item.productId === productId
          ? { ...item, quantity, subtotal: item.unitPrice * quantity }
          : item,
      )
    : product
      ? [
          ...cart.items,
          {
            productId,
            sku: product.sku,
            name: product.name,
            unitPrice: product.price,
            quantity,
            subtotal: product.price * quantity,
          },
        ]
      : cart.items;
  return {
    ...cart,
    items,
    itemCount: items.reduce((sum, item) => sum + item.quantity, 0),
    total: items.reduce((sum, item) => sum + item.subtotal, 0),
  };
}
