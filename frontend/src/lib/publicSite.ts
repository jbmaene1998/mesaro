import type { SupportedLocale } from "@/i18n";
import {
  DEFAULT_MARKETING_URL,
  pageUrl,
  stripTrailingSlash
} from "@/lib/publicSiteFiles";

export const DEFAULT_APP_URL = "https://app.example.test";
export const DEFAULT_SUPPORT_EMAIL = "support@example.test";
export const DEFAULT_SENDER_EMAIL = "noreply@example.test";
export const DEFAULT_PRODUCT_NAME = "Mesaro";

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

/** Empty by default so pages do not claim a hosting region. */
export const HOSTING_REGION = import.meta.env.VITE_HOSTING_REGION?.trim() ?? "";
export const HOSTING_PROVIDER = import.meta.env.VITE_HOSTING_PROVIDER?.trim() ?? "";

const PROVIDER_WORD: Record<SupportedLocale, string> = {
  en: "provider",
  nl: "provider",
  fr: "fournisseur",
  es: "proveedor"
};

/** Soft region sentence. Omitted unless VITE_HOSTING_REGION is set. */
export function hostingLocationSentence(locale: SupportedLocale): string {
  if (!HOSTING_REGION) {
    return "";
  }
  const provider = HOSTING_PROVIDER ? ` (${PROVIDER_WORD[locale]}: ${HOSTING_PROVIDER})` : "";
  switch (locale) {
    case "nl":
      return `De dienst wordt gehost op servers in ${HOSTING_REGION}${provider}.`;
    case "fr":
      return `Le service est heberge sur des serveurs en ${HOSTING_REGION}${provider}.`;
    case "es":
      return `El servicio se aloja en servidores en ${HOSTING_REGION}${provider}.`;
    default:
      return `The service is hosted on servers in ${HOSTING_REGION}${provider}.`;
  }
}

/** Replaces the default product name in user-facing copy. One pass. */
export function applyProductName(text: string, productName: string = PRODUCT_NAME): string {
  if (!text) {
    return text;
  }
  const name = productName.trim() || DEFAULT_PRODUCT_NAME;
  return text.split("{productName}").join(name).split("Mesaro").join(name);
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
  return fillPublicCopy(value, "en");
}

export function fillPublicCopy<T>(value: T, locale: SupportedLocale): T {
  if (typeof value === "string") {
    const hosting = hostingLocationSentence(locale);
    const withHosting = value.split("{hosting}").join(hosting ? `${hosting} ` : "");
    return applyProductName(withHosting.split("{supportEmail}").join(SUPPORT_EMAIL)) as T;
  }
  if (Array.isArray(value)) {
    return value.map((item) => fillPublicCopy(item, locale)) as T;
  }
  if (value !== null && typeof value === "object") {
    const copy: Record<string, unknown> = {};
    for (const [key, nested] of Object.entries(value as Record<string, unknown>)) {
      copy[key] = fillPublicCopy(nested, locale);
    }
    return copy as T;
  }
  return value;
}
