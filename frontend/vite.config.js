import fs from "node:fs";
import path from "node:path";
import { loadEnv } from "vite";
import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
import { DEFAULT_MARKETING_URL, renderRobots, renderSitemap, stripTrailingSlash } from "./src/lib/publicSiteFiles";
function assertProductionApiUrl() {
    var _a, _b;
    var apiUrl = (_b = (_a = process.env.VITE_API_URL) === null || _a === void 0 ? void 0 : _a.trim()) !== null && _b !== void 0 ? _b : "";
    if (!apiUrl) {
        throw new Error("VITE_API_URL is required for production builds. Example: https://api.example.com/api");
    }
    var parsed;
    try {
        parsed = new URL(apiUrl);
    }
    catch (_c) {
        throw new Error("VITE_API_URL is not a valid URL: ".concat(apiUrl));
    }
    var host = parsed.hostname.toLowerCase();
    if (host === "localhost" || host === "127.0.0.1" || host === "::1" || host === "[::1]") {
        throw new Error("VITE_API_URL must not point at localhost in a production build");
    }
}
function replaceAllLiteral(value, search, replacement) {
    return value.split(search).join(replacement);
}
function escapeHtml(value) {
    return replaceAllLiteral(replaceAllLiteral(replaceAllLiteral(replaceAllLiteral(value, "&", "&amp;"), "<", "&lt;"), ">", "&gt;"), '"', "&quot;");
}
function escapeJsString(value) {
    return replaceAllLiteral(replaceAllLiteral(value, "\\", "\\\\"), '"', '\\"');
}
function publicSiteFilesPlugin(marketingUrl, productName) {
    var origin = stripTrailingSlash(marketingUrl || DEFAULT_MARKETING_URL);
    var safeName = productName.trim() || "Agasari";
    var widgetPath = path.resolve(__dirname, "public/widget.js");
    var writeWidget = function (contents) { return contents.split("__PRODUCT_NAME__").join(escapeJsString(safeName)); };
    return {
        name: "public-site-files",
        configureServer: function (server) {
            server.middlewares.use(function (req, res, next) {
                var _a;
                var requestPath = (_a = req.url) === null || _a === void 0 ? void 0 : _a.split("?")[0];
                if (requestPath === "/widget.js") {
                    res.setHeader("Content-Type", "text/javascript; charset=utf-8");
                    res.end(writeWidget(fs.readFileSync(widgetPath, "utf8")));
                    return;
                }
                if (requestPath === "/sitemap.xml") {
                    res.setHeader("Content-Type", "application/xml; charset=utf-8");
                    res.end(renderSitemap(origin));
                    return;
                }
                if (requestPath === "/robots.txt") {
                    res.setHeader("Content-Type", "text/plain; charset=utf-8");
                    res.end(renderRobots(origin));
                    return;
                }
                next();
            });
        },
        generateBundle: function () {
            this.emitFile({ type: "asset", fileName: "sitemap.xml", source: renderSitemap(origin) });
            this.emitFile({ type: "asset", fileName: "robots.txt", source: renderRobots(origin) });
        },
        transformIndexHtml: function (html) {
            return html.replace("<title>Agasari</title>", "<title>".concat(escapeHtml(safeName), "</title>"));
        },
        closeBundle: function () {
            var built = path.resolve(__dirname, "dist/widget.js");
            if (fs.existsSync(built)) {
                fs.writeFileSync(built, writeWidget(fs.readFileSync(built, "utf8")));
            }
        }
    };
}
export default defineConfig(function (_a) {
    var _b, _c, _d, _e;
    var command = _a.command, mode = _a.mode;
    var fileEnv = loadEnv(mode, path.resolve(__dirname), "VITE_");
    var marketingUrl = ((_b = process.env.VITE_MARKETING_URL) === null || _b === void 0 ? void 0 : _b.trim()) || ((_c = fileEnv.VITE_MARKETING_URL) === null || _c === void 0 ? void 0 : _c.trim()) || DEFAULT_MARKETING_URL;
    var productName = ((_d = process.env.VITE_PRODUCT_NAME) === null || _d === void 0 ? void 0 : _d.trim()) || ((_e = fileEnv.VITE_PRODUCT_NAME) === null || _e === void 0 ? void 0 : _e.trim()) || "Agasari";
    if (command === "build" && mode === "production") {
        assertProductionApiUrl();
    }
    return {
        plugins: [react(), publicSiteFilesPlugin(marketingUrl, productName)],
        resolve: {
            alias: {
                "@": path.resolve(__dirname, "./src")
            }
        },
        test: {
            globals: true,
            environment: "jsdom",
            setupFiles: "./testing/unit/setup.ts",
            include: ["testing/unit/**/*.{test,spec}.{ts,tsx}"],
            css: true
        }
    };
});
