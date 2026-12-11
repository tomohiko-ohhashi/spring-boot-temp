/** Prices are integers in the currency's smallest unit (see V5__create_products.sql). */
const CURRENCY = "JPY";

// A fixed locale, so the server and the browser format prices the same way.
const priceFormat = new Intl.NumberFormat("ja-JP", { style: "currency", currency: CURRENCY });

export function formatPrice(amount: number) {
  return priceFormat.format(amount);
}

const approxFormats = new Map<string, Intl.NumberFormat>();

/**
 * A yen amount in another currency, e.g. "US$12.34", from a rate of 1 yen = `rate` of it. British
 * English, because it writes "US$" where American English writes a bare "$".
 */
export function formatConverted(amount: number, currency: string, rate: number) {
  let format = approxFormats.get(currency);
  if (!format) {
    format = new Intl.NumberFormat("en-GB", { style: "currency", currency });
    approxFormats.set(currency, format);
  }
  return format.format(amount * rate);
}
