import fs from "node:fs";
import path from "node:path";
import { loadEnv, type Plugin } from "vite";
import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
import { DEFAULT_MARKETING_URL, renderRobots, renderSitemap, stripTrailingSlash } from "./src/lib/publicSiteFiles";

function assertProductionApiUrl() {
  const apiUrl = process.env.VITE_API_URL?.trim() ?? "";
  if (!apiUrl) {
    throw new Error(
      "VITE_API_URL is required for production builds. Example: https://api.example.com/api"
    );
  }
  let parsed: URL;
  try {
    parsed = new URL(apiUrl);
  } catch {
    throw new Error(`VITE_API_URL is not a valid URL: ${apiUrl}`);
  }
  const host = parsed.hostname.toLowerCase();
  if (host === "localhost" || host === "127.0.0.1" || host === "::1" || host === "[::1]") {
    throw new Error("VITE_API_URL must not point at localhost in a production build");
  }
}

function replaceAllLiteral(value: string, search: string, replacement: string): string {
  return value.split(search).join(replacement);
}

function escapeHtml(value: string): string {
  return replaceAllLiteral(replaceAllLiteral(replaceAllLiteral(replaceAllLiteral(value, "&", "&amp;"), "<", "&lt;"), ">", "&gt;"), '"', "&quot;");
}

function escapeJsString(value: string): string {
  return replaceAllLiteral(replaceAllLiteral(value, "\\", "\\\\"), '"', '\\"');
}

function publicSiteFilesPlugin(marketingUrl: string, productName: string): Plugin {
  const origin = stripTrailingSlash(marketingUrl || DEFAULT_MARKETING_URL);
  const safeName = productName.trim() || "Agasari";
  const widgetPath = path.resolve(__dirname, "public/widget.js");
  const writeWidget = (contents: string) => contents.split("__PRODUCT_NAME__").join(escapeJsString(safeName));
  return {
    name: "public-site-files",
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const requestPath = req.url?.split("?")[0];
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
    generateBundle() {
      this.emitFile({ type: "asset", fileName: "sitemap.xml", source: renderSitemap(origin) });
      this.emitFile({ type: "asset", fileName: "robots.txt", source: renderRobots(origin) });
    },
    transformIndexHtml(html) {
      return html.replace("<title>Agasari</title>", `<title>${escapeHtml(safeName)}</title>`);
    },
    closeBundle() {
      const built = path.resolve(__dirname, "dist/widget.js");
      if (fs.existsSync(built)) {
        fs.writeFileSync(built, writeWidget(fs.readFileSync(built, "utf8")));
      }
    }
  };
}

export default defineConfig(({ command, mode }) => {
  const fileEnv = loadEnv(mode, path.resolve(__dirname), "VITE_");
  const marketingUrl =
    process.env.VITE_MARKETING_URL?.trim() || fileEnv.VITE_MARKETING_URL?.trim() || DEFAULT_MARKETING_URL;
  const productName =
    process.env.VITE_PRODUCT_NAME?.trim() || fileEnv.VITE_PRODUCT_NAME?.trim() || "Agasari";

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
