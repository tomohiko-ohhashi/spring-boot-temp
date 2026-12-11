import { describe, expect, it } from "vitest";
import { formatConverted, formatPrice } from "./money";

describe("money", () => {
  it("formats yen without decimals", () => {
    expect(formatPrice(1200)).toBe("￥1,200");
  });

  it("converts yen with a rate", () => {
    expect(formatConverted(1200, "USD", 0.0062)).toBe("US$7.44");
    expect(formatConverted(1200, "EUR", 0.0057)).toBe("€6.84");
  });
});
