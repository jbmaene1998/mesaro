import { describe, expect, it } from "vitest";

import { GUEST_RETENTION_PRIVACY, GUEST_RETENTION_SUMMARY } from "@/lib/guestRetentionCopy";
import {
  APP_URL,
  DEFAULT_APP_URL,
  DEFAULT_SENDER_EMAIL,
  DEFAULT_SUPPORT_EMAIL,
  applyProductName,
  fillSupportEmail,
  MARKETING_URL,
  PRODUCT_NAME,
  marketingAbsolute,
  marketingHreflang,
  SENDER_EMAIL,
  senderDomain,
  SUPPORT_EMAIL
} from "@/lib/publicSite";
import { DEFAULT_MARKETING_URL, renderRobots, renderSitemap } from "@/lib/publicSiteFiles";

describe("public site config", () => {
  it("uses placeholder defaults when Vite env vars are unset", () => {
    expect(APP_URL).toBe(DEFAULT_APP_URL);
    expect(MARKETING_URL).toBe(DEFAULT_MARKETING_URL);
    expect(SUPPORT_EMAIL).toBe(DEFAULT_SUPPORT_EMAIL);
    expect(SENDER_EMAIL).toBe(DEFAULT_SENDER_EMAIL);
    expect(APP_URL).toBe("https://app.example.test");
    expect(MARKETING_URL).toBe("https://www.example.test");
    expect(SUPPORT_EMAIL).toBe("support@example.test");
    expect(SENDER_EMAIL).toBe("noreply@example.test");
    expect(PRODUCT_NAME).toBe("Agasari");
    for (const value of [APP_URL, MARKETING_URL, SUPPORT_EMAIL, SENDER_EMAIL]) {
      expect(value).not.toContain("mesaro.com");
      expect(value).not.toContain("mesaro.app");
      expect(value).not.toContain("tsjap.com");
    }
  });

  it("builds marketing URLs and substitutes the support address", () => {
    expect(marketingAbsolute("/privacy")).toBe("https://www.example.test/privacy");
    expect(marketingHreflang("/faq").map((entry) => entry.href)).toEqual([
      "https://www.example.test/faq?lang=en",
      "https://www.example.test/faq?lang=nl",
      "https://www.example.test/faq?lang=fr",
      "https://www.example.test/faq?lang=es",
      "https://www.example.test/faq"
    ]);
    expect(senderDomain()).toBe("example.test");
    expect(senderDomain("noreply@calendar.example.test")).toBe("calendar.example.test");
    expect(fillSupportEmail("Contact {supportEmail}.")).toBe(`Contact ${SUPPORT_EMAIL}.`);
    expect(applyProductName("Welcome to Agasari", "Northstar")).toBe("Welcome to Northstar");
    expect(applyProductName("Welcome to Mesaro", "Northstar")).toBe("Welcome to Northstar");
    expect(applyProductName("Welcome to {productName}", "Northstar")).toBe("Welcome to Northstar");
    expect(applyProductName("Welcome to Agasari", "Super Agasari")).toBe("Welcome to Super Agasari");
    expect(fillSupportEmail("Agasari helps {supportEmail}.")).toBe(`Agasari helps ${SUPPORT_EMAIL}.`);
  });

  it("renders sitemap and robots from the marketing origin", () => {
    const sitemap = renderSitemap("https://www.example.test");
    const robots = renderRobots("https://www.example.test");
    expect(sitemap).toContain("<loc>https://www.example.test/</loc>");
    expect(sitemap).toContain("https://www.example.test/privacy");
    expect(sitemap).toContain('hreflang="fr" href="https://www.example.test/faq?lang=fr"');
    expect(robots).toContain("Sitemap: https://www.example.test/sitemap.xml");
    expect(sitemap).not.toContain("mesaro.com");
    expect(sitemap).not.toContain("mesaro.app");
    expect(robots).not.toContain("mesaro.com");
    expect(robots).not.toContain("mesaro.app");
  });

  it("escapes quotes in sitemap attributes", () => {
    const sitemap = renderSitemap('https://www.example.test/"><script>');
    expect(sitemap).toContain("https://www.example.test/&quot;&gt;&lt;script&gt;/");
    expect(sitemap).not.toContain('href="https://www.example.test/">');
  });
});

describe("guest retention copy", () => {
  it("says guest data is anonymised after 365 days in every language", () => {
    expect(GUEST_RETENTION_SUMMARY.en).toMatch(/anonymised after 365 days/i);
    expect(GUEST_RETENTION_SUMMARY.nl).toMatch(/365 dagen/);
    expect(GUEST_RETENTION_SUMMARY.nl).toMatch(/geanonimiseerd/);
    expect(GUEST_RETENTION_SUMMARY.fr).toMatch(/365 jours/);
    expect(GUEST_RETENTION_SUMMARY.fr).toMatch(/anonymis/i);
    expect(GUEST_RETENTION_SUMMARY.es).toMatch(/365 días/);
    expect(GUEST_RETENTION_SUMMARY.es).toMatch(/anonimizan/);

    for (const locale of ["en", "nl", "fr", "es"] as const) {
      const summary = GUEST_RETENTION_SUMMARY[locale];
      const privacy = GUEST_RETENTION_PRIVACY[locale].join(" ");
      expect(summary).not.toMatch(/30/);
      expect(privacy).toMatch(/365/);
      expect(privacy).not.toMatch(/30/);
    }
  });
});
