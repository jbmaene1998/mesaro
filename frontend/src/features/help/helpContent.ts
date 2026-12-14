import type { SupportedLocale } from "@/i18n";

const modules = import.meta.glob("../../content/help/*/*.md", {
  eager: true,
  query: "?raw",
  import: "default"
}) as Record<string, string>;

export const HELP_ARTICLE_IDS = [
  "getting-started",
  "booking-widget",
  "managing-reservations",
  "guest-cancellations",
  "billing-and-vat",
  "data-export-and-privacy",
  "contact-support"
] as const;

export type HelpArticleId = (typeof HELP_ARTICLE_IDS)[number];

const SOURCE_COMMIT = "96851220f72205fda36238a7dc9a72253b26cc8a";

export function helpSourceCommit() {
  return SOURCE_COMMIT;
}

function readArticle(locale: SupportedLocale, id: string) {
  const match = Object.entries(modules).find(([path]) =>
    path.endsWith(`/help/${locale}/${id}.md`)
  );
  return match?.[1] ?? null;
}

export function getHelpArticle(locale: SupportedLocale, id: string) {
  const localized = readArticle(locale, id);
  if (localized) {
    return { markdown: localized, sourceLocale: locale, fellBack: false };
  }
  const english = readArticle("en", id);
  if (!english) {
    return null;
  }
  return { markdown: english, sourceLocale: "en" as const, fellBack: locale !== "en" };
}

export function articleTitle(markdown: string, fallback: string) {
  const heading = markdown
    .split("\n")
    .map((line) => line.trim())
    .find((line) => line.startsWith("# "));
  return heading ? heading.replace(/^#\s+/, "") : fallback;
}

export function isHelpArticleId(value: string): value is HelpArticleId {
  return (HELP_ARTICLE_IDS as readonly string[]).includes(value);
}
