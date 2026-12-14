import { readdirSync, readFileSync } from "node:fs";
import path from "node:path";

import { describe, expect, it } from "vitest";

import { getHelpArticle, helpSourceCommit } from "@/features/help/helpContent";

const contentRoot = path.resolve(__dirname, "../../../../src/content/help");

function markdownFiles() {
  return ["en", "nl", "fr", "es"].flatMap((locale) =>
    readdirSync(path.join(contentRoot, locale))
      .filter((name) => name.endsWith(".md"))
      .map((name) => path.join(contentRoot, locale, name))
  );
}

describe("help content from the support kit", () => {
  it("names the source commit and omits unconfirmed answers", () => {
    expect(helpSourceCommit()).toBe("96851220f72205fda36238a7dc9a72253b26cc8a");
    const files = markdownFiles();
    expect(files.length).toBe(28);
    for (const file of files) {
      const text = readFileSync(file, "utf8");
      expect(text).not.toMatch(/\[CONFIRM\]/);
      expect(text).not.toMatch(/\[OPEN\]/);
      expect(text).not.toContain("support@tsjap.com");
      expect(text).toContain("96851220f72205fda36238a7dc9a72253b26cc8a");
    }
  });

  it("keeps the price answer and replaces the trial answer with a placeholder", () => {
    const article = getHelpArticle("en", "getting-started");
    expect(article?.markdown).toContain("EUR 49.99 per restaurant per month, excluding VAT");
    expect(article?.markdown).toContain("PLACEHOLDER: content from Support");
    expect(article?.markdown).not.toContain("14 days");
  });

  it("uses the Dutch kit and marks it for human review", () => {
    const article = getHelpArticle("nl", "getting-started");
    expect(article?.fellBack).toBe(false);
    expect(article?.markdown).toContain("nog niet nagelezen door een moedertaalspreker");
    expect(article?.markdown).toContain("EUR 49,99 per restaurant per maand exclusief btw");
  });
});
