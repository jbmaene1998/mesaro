import {
  DEFAULT_MARKETING_URL,
  pageUrl,
  stripTrailingSlash
} from "@/lib/publicSiteFiles";

export const DEFAULT_APP_URL = "https://app.example.test";
export const DEFAULT_SUPPORT_EMAIL = "support@example.test";
export const DEFAULT_SENDER_EMAIL = "noreply@example.test";
export const DEFAULT_PRODUCT_NAME = "Agasari";

function configured(value: string | undefined, fallback: string): string {
  const trimmed = value?.trim();
  return trimmed ? trimmed : fallback;
}

/** App origin baked in at build time. Unset builds keep the placeholder. */
export const APP_URL = stripTrailingSlash(configured(import.meta.env.VITE_APP_URL, DEFAULT_APP_URL));

/** Marketing origin used for canonical links, Open Graph, and the sitemap. */
export const MARKETING_URL = stripTrailingSlash(
  configured(import.meta.env.VITE_MARKETING_URL, DEFAULT_MARKETING_URL)
);

export const SUPPORT_EMAIL = configured(import.meta.env.VITE_SUPPORT_EMAIL, DEFAULT_SUPPORT_EMAIL);
export const SENDER_EMAIL = configured(import.meta.env.VITE_SENDER_EMAIL, DEFAULT_SENDER_EMAIL);
export const PRODUCT_NAME = configured(import.meta.env.VITE_PRODUCT_NAME, DEFAULT_PRODUCT_NAME);

/**
 * Replaces the product-name tokens in user-facing copy.
 * One left-to-right pass, so a custom name is not scanned again.
 * `{productName}` and the current default are the tokens. `Mesaro` remains
 * so any leftover copy still follows the setting.
 */
const PRODUCT_NAME_TOKENS = ["{productName}", DEFAULT_PRODUCT_NAME, "Mesaro"] as const;

export function applyProductName(text: string, productName: string = PRODUCT_NAME): string {
  if (!text) {
    return text;
  }
  const name = productName.trim() || DEFAULT_PRODUCT_NAME;
  let result = "";
  let index = 0;
  while (index < text.length) {
    const token = PRODUCT_NAME_TOKENS.find((candidate) => text.startsWith(candidate, index));
    if (token) {
      result += name;
      index += token.length;
    } else {
      result += text[index];
      index += 1;
    }
  }
  return result;
}

/**
 * Origin for booking links and the embed snippet.
 * A set VITE_APP_URL wins. Otherwise the page origin is used so local dev
 * does not advertise the placeholder host.
 */
export function appBaseUrl(): string {
  const fromEnv = import.meta.env.VITE_APP_URL?.trim();
  if (fromEnv) {
    return stripTrailingSlash(fromEnv);
  }
  if (typeof window !== "undefined" && window.location?.origin) {
    return window.location.origin;
  }
  return DEFAULT_APP_URL;
}

export function senderDomain(email: string = SENDER_EMAIL): string {
  const at = email.lastIndexOf("@");
  if (at < 0 || at >= email.length - 1) {
    return "example.test";
  }
  return email.slice(at + 1).trim().toLowerCase();
}

export function marketingAbsolute(path = "/"): string {
  return pageUrl(MARKETING_URL, path);
}

export function marketingHreflang(path = "/"): Array<{ locale: string; href: string }> {
  const page = marketingAbsolute(path);
  const withLang = (locale: string) => `${page}${page.includes("?") ? "&" : "?"}lang=${locale}`;
  return [
    { locale: "en", href: withLang("en") },
    { locale: "nl", href: withLang("nl") },
    { locale: "fr", href: withLang("fr") },
    { locale: "es", href: withLang("es") },
    { locale: "x-default", href: page }
  ];
}

export function fillSupportEmail<T>(value: T): T {
  if (typeof value === "string") {
    return applyProductName(value.split("{supportEmail}").join(SUPPORT_EMAIL)) as T;
  }
  if (Array.isArray(value)) {
    return value.map((item) => fillSupportEmail(item)) as T;
  }
  if (value !== null && typeof value === "object") {
    const copy: Record<string, unknown> = {};
    for (const [key, nested] of Object.entries(value as Record<string, unknown>)) {
      copy[key] = fillSupportEmail(nested);
    }
    return copy as T;
  }
  return value;
}
