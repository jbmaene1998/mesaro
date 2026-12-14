import cookiesEn from "@/content/legal/en/cookies.md?raw";
import dpaEn from "@/content/legal/en/dpa.md?raw";
import legalEn from "@/content/legal/en/legal-notice.md?raw";
import privacyEn from "@/content/legal/en/privacy.md?raw";
import termsEn from "@/content/legal/en/terms.md?raw";
import cookiesEs from "@/content/legal/es/cookies.md?raw";
import dpaEs from "@/content/legal/es/dpa.md?raw";
import legalEs from "@/content/legal/es/legal-notice.md?raw";
import privacyEs from "@/content/legal/es/privacy.md?raw";
import termsEs from "@/content/legal/es/terms.md?raw";
import cookiesFr from "@/content/legal/fr/cookies.md?raw";
import dpaFr from "@/content/legal/fr/dpa.md?raw";
import legalFr from "@/content/legal/fr/legal-notice.md?raw";
import privacyFr from "@/content/legal/fr/privacy.md?raw";
import termsFr from "@/content/legal/fr/terms.md?raw";
import cookiesNl from "@/content/legal/nl/cookies.md?raw";
import dpaNl from "@/content/legal/nl/dpa.md?raw";
import legalNl from "@/content/legal/nl/legal-notice.md?raw";
import privacyNl from "@/content/legal/nl/privacy.md?raw";
import termsNl from "@/content/legal/nl/terms.md?raw";
import type { SupportedLocale } from "@/i18n";

export type LegalDocumentId = "privacy" | "terms" | "dpa" | "cookies" | "legal-notice";

const DOCUMENTS: Record<SupportedLocale, Record<LegalDocumentId, string>> = {
  en: { privacy: privacyEn, terms: termsEn, dpa: dpaEn, cookies: cookiesEn, "legal-notice": legalEn },
  nl: { privacy: privacyNl, terms: termsNl, dpa: dpaNl, cookies: cookiesNl, "legal-notice": legalNl },
  fr: { privacy: privacyFr, terms: termsFr, dpa: dpaFr, cookies: cookiesFr, "legal-notice": legalFr },
  es: { privacy: privacyEs, terms: termsEs, dpa: dpaEs, cookies: cookiesEs, "legal-notice": legalEs }
};

export function legalMarkdown(locale: SupportedLocale, documentId: LegalDocumentId): string {
  return DOCUMENTS[locale][documentId] ?? DOCUMENTS.en[documentId];
}
