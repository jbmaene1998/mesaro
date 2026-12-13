import { describe, expect, it } from "vitest";

import { isEuVatNumber, normalizeVatNumber } from "@/features/auth/register-utils";

describe("isEuVatNumber", () => {
  it("accepts a synthetic EU format and rejects other shapes", () => {
    expect(normalizeVatNumber("be 0123456749")).toBe("BE0123456749");
    expect(isEuVatNumber("BE0123456749")).toBe(true);
    expect(isEuVatNumber("NL123456789B01")).toBe(true);
    expect(isEuVatNumber("US123456789")).toBe(false);
    expect(isEuVatNumber("")).toBe(false);
  });
});
