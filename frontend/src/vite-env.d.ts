/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_API_URL?: string;
  readonly VITE_APP_URL?: string;
  readonly VITE_MARKETING_URL?: string;
  readonly VITE_SUPPORT_EMAIL?: string;
  readonly VITE_SENDER_EMAIL?: string;
  readonly VITE_PRODUCT_NAME?: string;
  readonly VITE_HOSTING_REGION?: string;
  readonly VITE_HOSTING_PROVIDER?: string;
  readonly VITE_STRIPE_PUBLISHABLE_KEY?: string;
  readonly VITE_ANALYTICS_API_ENABLED?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
