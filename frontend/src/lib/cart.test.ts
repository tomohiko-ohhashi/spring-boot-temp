import { describe, expect, it } from "vitest";
import { withQuantity } from "./cart";

const mug = {
  productId: "m",
  sku: "MUG",
  name: "Mug",
  unitPrice: 1200,
  quantity: 1,
  subtotal: 1200,
};
const cart = { items: [mug], itemCount: 1, total: 1200, expiresAt: null };

describe("withQuantity", () => {
  it("changes a line and the totals", () => {
    const next = withQuantity(cart, "m", 3);
    expect(next.items[0]).toMatchObject({ quantity: 3, subtotal: 3600 });
    expect(next).toMatchObject({ itemCount: 3, total: 3600 });
  });

  it("adds a new product at the end", () => {
    const next = withQuantity(cart, "p", 2, { sku: "PLATE", name: "Plate", price: 500 });
    expect(next.items.map((item) => item.productId)).toEqual(["m", "p"]);
    expect(next).toMatchObject({ itemCount: 3, total: 2200 });
  });

  it("leaves the cart alone for an unknown product without details", () => {
    expect(withQuantity(cart, "p", 2)).toEqual(cart);
  });
});
