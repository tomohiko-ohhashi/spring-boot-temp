/** Prices are integers in the currency's smallest unit (see V5__create_products.sql). */
const CURRENCY = "JPY";

// A fixed locale, so the server and the browser format prices the same way.
const priceFormat = new Intl.NumberFormat("ja-JP", { style: "currency", currency: CURRENCY });

export function formatPrice(amount: number) {
  return priceFormat.format(amount);
}
