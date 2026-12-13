/** Neutral placeholder. Real environments override this with MARKETING_URL / VITE_MARKETING_URL. */
export declare const DEFAULT_MARKETING_URL = "https://www.example.test";
export declare function stripTrailingSlash(url: string): string;
export declare function pageUrl(marketingUrl: string, path: string): string;
export declare function renderSitemap(marketingUrl: string): string;
export declare function renderRobots(marketingUrl: string): string;
