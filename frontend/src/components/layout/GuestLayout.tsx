import { useQuery } from "@tanstack/react-query";
import type { PropsWithChildren } from "react";
import { Outlet, useParams, useSearchParams } from "react-router-dom";

import { BrandLogo } from "@/components/layout/BrandLogo";
import { LegalLinks } from "@/components/layout/LegalLinks";
import { getRestaurantBySlug } from "@/features/booking/api";
import { useI18n } from "@/i18n";
import type { SupportedLocale } from "@/i18n";

function usePublicRestaurantName() {
  const params = useParams();
  const [searchParams] = useSearchParams();
  const slug = params.slug ?? searchParams.get("restaurantSlug") ?? searchParams.get("slug") ?? "";

  const restaurantQuery = useQuery({
    queryKey: ["guest-restaurant", slug],
    queryFn: () => getRestaurantBySlug(slug),
    enabled: Boolean(slug)
  });

  return restaurantQuery.data?.name ?? "";
}

export function GuestLayout({ children }: PropsWithChildren) {
  const { locale, setLocale, t } = useI18n();
  const poweredBy = locale === "nl" ? "Aangedreven door" : locale === "fr" ? "Propulse par" : locale === "es" ? "Impulsado por" : "Powered by";
  const restaurantName = usePublicRestaurantName();

  return (
    <div className="min-h-screen bg-muted/10 text-foreground">
      <header className="border-b bg-background/95">
        <div className="mx-auto flex h-14 max-w-3xl items-center justify-between gap-3 px-4">
          <div className="truncate text-sm font-medium text-muted-foreground">{restaurantName}</div>
          <label className="flex items-center gap-2 text-xs text-muted-foreground">
            <span className="sr-only">{t("common.language")}</span>
            <select
              value={locale}
              onChange={(event) => setLocale(event.target.value as SupportedLocale)}
              aria-label={t("common.language")}
              className="h-8 rounded-md border border-input bg-background px-2 text-xs text-foreground"
            >
              <option value="en">EN</option>
              <option value="nl">NL</option>
              <option value="fr">FR</option>
              <option value="es">ES</option>
            </select>
          </label>
        </div>
      </header>

      <main className="mx-auto flex min-h-[calc(100vh-7rem)] w-full max-w-[600px] items-center justify-center px-4 py-8">
        {children ?? <Outlet />}
      </main>

      <footer className="border-t py-4 text-center text-xs text-muted-foreground/80">
        <LegalLinks className="mb-3 flex flex-wrap justify-center gap-x-4 gap-y-2 px-4" />
        <div className="inline-flex items-center gap-2">
          <span>{poweredBy}</span>
          <BrandLogo imageClassName="h-11" />
        </div>
      </footer>
    </div>
  );
}
