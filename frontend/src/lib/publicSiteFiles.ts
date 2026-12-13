/** Neutral placeholder. Real environments override this with MARKETING_URL / VITE_MARKETING_URL. */
export const DEFAULT_MARKETING_URL = "https://www.example.test";

export function stripTrailingSlash(url: string): string {
  return url.replace(/\/+$/, "");
}

const SITEMAP_PAGES: Array<{ path: string; changefreq: string; priority: string; hreflang: boolean }> = [
  { path: "/", changefreq: "weekly", priority: "1.0", hreflang: true },
  { path: "/features", changefreq: "monthly", priority: "0.9", hreflang: true },
  { path: "/pricing", changefreq: "monthly", priority: "0.9", hreflang: true },
  { path: "/about", changefreq: "monthly", priority: "0.7", hreflang: true },
  { path: "/faq", changefreq: "monthly", priority: "0.7", hreflang: true },
  { path: "/contact", changefreq: "yearly", priority: "0.6", hreflang: true },
  { path: "/privacy", changefreq: "yearly", priority: "0.4", hreflang: false },
  { path: "/terms", changefreq: "yearly", priority: "0.4", hreflang: false }
];

const HREFLANGS = ["en", "nl", "fr", "es"] as const;

function xmlEscape(value: string): string {
  return value
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&apos;");
}

export function pageUrl(marketingUrl: string, path: string): string {
  const origin = stripTrailingSlash(marketingUrl);
  if (!path || path === "/") {
    return `${origin}/`;
  }
  return `${origin}${path.startsWith("/") ? path : `/${path}`}`;
}

export function renderSitemap(marketingUrl: string): string {
  const origin = stripTrailingSlash(marketingUrl || DEFAULT_MARKETING_URL);
  const urls = SITEMAP_PAGES.map((page) => {
    const loc = pageUrl(origin, page.path);
    const alternates = page.hreflang
      ? [
          ...HREFLANGS.map(
            (locale) =>
              `    <xhtml:link rel="alternate" hreflang="${locale}" href="${xmlEscape(`${loc}${loc.includes("?") ? "&" : "?"}lang=${locale}`)}"/>`
          ),
          `    <xhtml:link rel="alternate" hreflang="x-default" href="${xmlEscape(loc)}"/>`
        ].join("\n")
      : "";
    return [
      "  <url>",
      `    <loc>${xmlEscape(loc)}</loc>`,
      `    <changefreq>${page.changefreq}</changefreq>`,
      `    <priority>${page.priority}</priority>`,
      alternates,
      "  </url>"
    ]
      .filter((line) => line !== "")
      .join("\n");
  }).join("\n\n");

  return `<?xml version="1.0" encoding="UTF-8"?>
<urlset
  xmlns="http://www.sitemaps.org/schemas/sitemap/0.9"
  xmlns:xhtml="http://www.w3.org/1999/xhtml"
>

${urls}

</urlset>
`;
}

export function renderRobots(marketingUrl: string): string {
  const origin = stripTrailingSlash(marketingUrl || DEFAULT_MARKETING_URL);
  return `User-agent: *
Allow: /

# App routes — not intended for indexing
Disallow: /dashboard
Disallow: /dashboard/
Disallow: /register
Disallow: /login
Disallow: /embed/
Disallow: /r/

Sitemap: ${origin}/sitemap.xml
`;
}
