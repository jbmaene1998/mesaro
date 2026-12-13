import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";

import { LegalDocumentPage } from "@/features/legal/LegalDocumentPage";
import { renderLegalMarkdown } from "@/features/legal/renderLegalMarkdown";
import { I18nProvider } from "@/i18n";

const DOCUMENTS = ["privacy", "terms", "dpa", "cookies", "legal-notice"] as const;

describe("legal markdown pages", () => {
  it("renders the legal placeholder for every document", () => {
    for (const documentId of DOCUMENTS) {
      const view = render(
        <I18nProvider>
          <MemoryRouter>
            <LegalDocumentPage documentId={documentId} />
          </MemoryRouter>
        </I18nProvider>
      );
      expect(screen.getByText("PLACEHOLDER: text from Legal")).toBeInTheDocument();
      view.unmount();
    }
  });

  it("renders headings and safe links from markdown", () => {
    render(
      <MemoryRouter>
        <div>{renderLegalMarkdown("# Title\n\nSee the [notice](/cookies).\n\n- One")}</div>
      </MemoryRouter>
    );
    expect(screen.getByRole("heading", { name: "Title" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "notice" })).toHaveAttribute("href", "/cookies");
    expect(screen.getByText("One")).toBeInTheDocument();
  });
});
