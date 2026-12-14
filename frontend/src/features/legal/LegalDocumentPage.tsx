import { legalMarkdown, type LegalDocumentId } from "@/features/legal/legal-documents";
import { renderLegalMarkdown } from "@/features/legal/renderLegalMarkdown";
import { useI18n } from "@/i18n";

export function LegalDocumentPage({ documentId }: { documentId: LegalDocumentId }) {
  const { locale } = useI18n();
  const markdown = legalMarkdown(locale, documentId);

  return (
    <article className="mx-auto flex w-full max-w-3xl flex-col gap-4 px-4 py-10">
      {renderLegalMarkdown(markdown)}
    </article>
  );
}
