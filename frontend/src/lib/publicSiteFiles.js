var __spreadArray = (this && this.__spreadArray) || function (to, from, pack) {
    if (pack || arguments.length === 2) for (var i = 0, l = from.length, ar; i < l; i++) {
        if (ar || !(i in from)) {
            if (!ar) ar = Array.prototype.slice.call(from, 0, i);
            ar[i] = from[i];
        }
    }
    return to.concat(ar || Array.prototype.slice.call(from));
};
/** Neutral placeholder. Real environments override this with MARKETING_URL / VITE_MARKETING_URL. */
export var DEFAULT_MARKETING_URL = "https://www.example.test";
export function stripTrailingSlash(url) {
    return url.replace(/\/+$/, "");
}
var SITEMAP_PAGES = [
    { path: "/", changefreq: "weekly", priority: "1.0", hreflang: true },
    { path: "/features", changefreq: "monthly", priority: "0.9", hreflang: true },
    { path: "/pricing", changefreq: "monthly", priority: "0.9", hreflang: true },
    { path: "/about", changefreq: "monthly", priority: "0.7", hreflang: true },
    { path: "/faq", changefreq: "monthly", priority: "0.7", hreflang: true },
    { path: "/contact", changefreq: "yearly", priority: "0.6", hreflang: true },
    { path: "/privacy", changefreq: "yearly", priority: "0.4", hreflang: false },
    { path: "/terms", changefreq: "yearly", priority: "0.4", hreflang: false }
];
var HREFLANGS = ["en", "nl", "fr", "es"];
function xmlEscape(value) {
    return value
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&apos;");
}
export function pageUrl(marketingUrl, path) {
    var origin = stripTrailingSlash(marketingUrl);
    if (!path || path === "/") {
        return "".concat(origin, "/");
    }
    return "".concat(origin).concat(path.startsWith("/") ? path : "/".concat(path));
}
export function renderSitemap(marketingUrl) {
    var origin = stripTrailingSlash(marketingUrl || DEFAULT_MARKETING_URL);
    var urls = SITEMAP_PAGES.map(function (page) {
        var loc = pageUrl(origin, page.path);
        var alternates = page.hreflang
            ? __spreadArray(__spreadArray([], HREFLANGS.map(function (locale) {
                return "    <xhtml:link rel=\"alternate\" hreflang=\"".concat(locale, "\" href=\"").concat(xmlEscape("".concat(loc).concat(loc.includes("?") ? "&" : "?", "lang=").concat(locale)), "\"/>");
            }), true), [
                "    <xhtml:link rel=\"alternate\" hreflang=\"x-default\" href=\"".concat(xmlEscape(loc), "\"/>")
            ], false).join("\n")
            : "";
        return [
            "  <url>",
            "    <loc>".concat(xmlEscape(loc), "</loc>"),
            "    <changefreq>".concat(page.changefreq, "</changefreq>"),
            "    <priority>".concat(page.priority, "</priority>"),
            alternates,
            "  </url>"
        ]
            .filter(function (line) { return line !== ""; })
            .join("\n");
    }).join("\n\n");
    return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<urlset\n  xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\"\n  xmlns:xhtml=\"http://www.w3.org/1999/xhtml\"\n>\n\n".concat(urls, "\n\n</urlset>\n");
}
export function renderRobots(marketingUrl) {
    var origin = stripTrailingSlash(marketingUrl || DEFAULT_MARKETING_URL);
    return "User-agent: *\nAllow: /\n\n# App routes \u2014 not intended for indexing\nDisallow: /dashboard\nDisallow: /dashboard/\nDisallow: /register\nDisallow: /login\nDisallow: /embed/\nDisallow: /r/\n\nSitemap: ".concat(origin, "/sitemap.xml\n");
}
