import { readFileSync, readdirSync, statSync } from "node:fs";
import path from "node:path";
import { describe, expect, it } from "vitest";

const FRONTEND_ROOT = path.resolve(__dirname, "../../../../");

function collectFiles(directory: string): string[] {
  return readdirSync(directory).flatMap((entry) => {
    const fullPath = path.join(directory, entry);
    if (statSync(fullPath).isDirectory()) {
      return collectFiles(fullPath);
    }
    return [fullPath];
  });
}

const FORBIDDEN_FONT_HOSTS = new Set(["fonts.googleapis.com", "fonts.gstatic.com"]);

function hostnameOf(candidate: string): string | null {
  const normalized = candidate.startsWith("//") ? `https:${candidate}` : candidate;
  try {
    return new URL(normalized).hostname;
  } catch {
    return null;
  }
}

function requestsForbiddenFontHost(text: string): boolean {
  const candidates = text.match(/(?:https?:)?\/\/[^\s"'`)]+/g) ?? [];
  return candidates.some((candidate) => {
    const hostname = hostnameOf(candidate);
    return hostname !== null && FORBIDDEN_FONT_HOSTS.has(hostname);
  });
}

describe("self-hosted marketing fonts", () => {
  it("does not request Google font hosts", () => {
    const files = [
      ...collectFiles(path.join(FRONTEND_ROOT, "src")),
      path.join(FRONTEND_ROOT, "index.html")
    ];
    const offenders = files.filter((file) => requestsForbiddenFontHost(readFileSync(file, "utf8")));
    expect(offenders).toEqual([]);
  });

  it("bundles woff2 files for Syne and Instrument Serif", () => {
    const css = readFileSync(path.join(FRONTEND_ROOT, "src/features/marketing/fonts/faces.css"), "utf8");
    expect(css).toContain('font-family: "Syne"');
    expect(css).toContain('font-family: "Instrument Serif"');
    expect(css).toContain("syne-latin-500-normal.woff2");
    expect(css).toContain("instrument-serif-latin-400-italic.woff2");
    expect(statSync(path.join(FRONTEND_ROOT, "src/features/marketing/fonts/syne-latin-700-normal.woff2")).size).toBeGreaterThan(1000);
  });
});
