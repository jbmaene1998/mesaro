import { useState } from "react";
import { Link } from "react-router-dom";

import { Button } from "@/components/ui/button";
import { useI18n } from "@/i18n";
import { getAnalyticsConsent, setAnalyticsConsent } from "@/lib/analytics-consent";

const BANNER_COPY = {
  en: {
    body: "Optional analytics help us improve the product. Nothing is sent until you choose.",
    privacy: "Cookie notice",
    decline: "Reject",
    accept: "Accept"
  },
  nl: {
    body: "Optionele analytics helpen ons het product te verbeteren. Er wordt niets verstuurd tot je kiest.",
    privacy: "Cookieverklaring",
    decline: "Weigeren",
    accept: "Accepteren"
  },
  fr: {
    body: "L'analytique optionnelle nous aide a ameliorer le produit. Rien n'est envoye avant votre choix.",
    privacy: "Notice cookies",
    decline: "Refuser",
    accept: "Accepter"
  },
  es: {
    body: "La analitica opcional nos ayuda a mejorar el producto. No se envia nada hasta que elijas.",
    privacy: "Aviso de cookies",
    decline: "Rechazar",
    accept: "Aceptar"
  }
} as const;

export function AnalyticsConsentBanner() {
  const { locale } = useI18n();
  const copy = BANNER_COPY[locale] ?? BANNER_COPY.en;
  const [consent, setConsent] = useState(() => getAnalyticsConsent());

  if (consent !== null) {
    return null;
  }

  return (
    <div className="fixed bottom-0 left-0 right-0 z-50 border-t bg-background/95 backdrop-blur supports-[backdrop-filter]:bg-background/80">
      <div className="mx-auto flex max-w-6xl flex-col gap-3 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
        <p className="text-sm text-muted-foreground">
          {copy.body}{" "}
          <Link to="/cookies" className="underline underline-offset-2 hover:text-foreground">
            {copy.privacy}
          </Link>
        </p>
        <div className="flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="min-w-28"
            onClick={() => {
              setAnalyticsConsent("denied");
              setConsent("denied");
            }}
          >
            {copy.decline}
          </Button>
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="min-w-28"
            onClick={() => {
              setAnalyticsConsent("granted");
              setConsent("granted");
            }}
          >
            {copy.accept}
          </Button>
        </div>
      </div>
    </div>
  );
}
