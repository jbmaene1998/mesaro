import { useQuery } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState } from "react";
import { Link } from "react-router-dom";

import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader } from "@/components/ui/card";
import {
  buildSetupGuideSteps,
  setupGuideDismissKey,
  type OnboardingGuideStatus
} from "@/features/onboarding/setupGuide";
import { getOnboardingGuide } from "@/features/onboarding/setupGuideApi";
import { useSelectedRestaurantId, useUserRole } from "@/hooks/use-auth";
import { useI18n } from "@/i18n";
import { cn } from "@/lib/utils";

const PANEL_COPY = {
  en: {
    title: "Setup guide",
    subtitle: "These steps follow your account. They do not change when you only click around.",
    progress: "{done} of {total} complete",
    dismiss: "Hide setup guide",
    reopen: "Show setup guide",
    done: "Done",
    todo: "To do",
    loading: "Loading setup guide",
    error: "The setup guide could not be loaded.",
    retry: "Retry",
    allDone: "Every setup step is complete. You can hide this guide and open it again later."
  },
  nl: {
    title: "Setupgids",
    subtitle: "Deze stappen volgen je account. Ze veranderen niet als je alleen klikt.",
    progress: "{done} van {total} klaar",
    dismiss: "Setupgids verbergen",
    reopen: "Setupgids tonen",
    done: "Klaar",
    todo: "Te doen",
    loading: "Setupgids laden",
    error: "De setupgids kon niet geladen worden.",
    retry: "Opnieuw",
    allDone: "Elke setupstap is klaar. Je kunt deze gids verbergen en later opnieuw openen."
  },
  fr: {
    title: "Guide de configuration",
    subtitle: "Ces etapes suivent votre compte. Elles ne changent pas si vous cliquez seulement.",
    progress: "{done} sur {total} terminees",
    dismiss: "Masquer le guide",
    reopen: "Afficher le guide",
    done: "Termine",
    todo: "A faire",
    loading: "Chargement du guide",
    error: "Le guide de configuration n'a pas pu etre charge.",
    retry: "Reessayer",
    allDone: "Toutes les etapes sont terminees. Vous pouvez masquer ce guide et le rouvrir plus tard."
  },
  es: {
    title: "Guia de configuracion",
    subtitle: "Estos pasos siguen tu cuenta. No cambian si solo haces clic.",
    progress: "{done} de {total} listas",
    dismiss: "Ocultar guia",
    reopen: "Mostrar guia",
    done: "Listo",
    todo: "Pendiente",
    loading: "Cargando la guia",
    error: "No se pudo cargar la guia de configuracion.",
    retry: "Reintentar",
    allDone: "Todos los pasos estan listos. Puedes ocultar esta guia y abrirla mas tarde."
  }
} as const;

export function SetupGuideCard({
  status,
  onDismiss
}: {
  status: OnboardingGuideStatus;
  onDismiss: () => void;
}) {
  const { locale } = useI18n();
  const copy = PANEL_COPY[locale] ?? PANEL_COPY.en;
  const steps = buildSetupGuideSteps(status, locale);
  const done = steps.filter((step) => step.complete).length;
  const headingRef = useRef<HTMLHeadingElement>(null);
  const labelId = useId();

  useEffect(() => {
    headingRef.current?.focus();
  }, []);

  return (
    <Card>
      <CardHeader className="flex flex-row items-start justify-between gap-4 space-y-0">
        <div className="space-y-1.5">
          <h2
            ref={headingRef}
            tabIndex={-1}
            className="text-lg font-semibold leading-snug tracking-tight outline-none focus-visible:ring-1 focus-visible:ring-ring"
          >
            {copy.title}
          </h2>
          <CardDescription>{copy.subtitle}</CardDescription>
          <p id={labelId} className="text-sm text-muted-foreground">
            {copy.progress.replace("{done}", String(done)).replace("{total}", String(steps.length))}
          </p>
        </div>
        <Button type="button" variant="ghost" size="sm" onClick={onDismiss}>
          {copy.dismiss}
        </Button>
      </CardHeader>
      <CardContent className="space-y-4">
        <div
          className="h-2 w-full overflow-hidden rounded-full bg-muted"
          role="progressbar"
          aria-labelledby={labelId}
          aria-valuemin={0}
          aria-valuemax={steps.length}
          aria-valuenow={done}
        >
          <div
            className="h-full rounded-full bg-primary"
            style={{ width: `${steps.length === 0 ? 0 : (done / steps.length) * 100}%` }}
          />
        </div>
        {done === steps.length ? <p className="text-sm text-success">{copy.allDone}</p> : null}
        <ol className="space-y-3">
          {steps.map((step, index) => (
            <li key={step.id} className="rounded-md border p-3">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                <div className="min-w-0 space-y-1">
                  <p className={cn("text-sm font-medium", step.complete ? "text-success" : "text-foreground")}>
                    <span className="mr-2 text-muted-foreground">{index + 1}.</span>
                    {step.title}
                    <span className="sr-only">. {step.complete ? copy.done : copy.todo}</span>
                  </p>
                  <p className="text-sm text-muted-foreground">{step.help}</p>
                  <p className="text-xs font-medium uppercase tracking-wide text-muted-foreground">
                    {step.complete ? copy.done : copy.todo}
                  </p>
                </div>
                <Button asChild variant="outline" size="sm" className="shrink-0">
                  <Link to={step.linkTo}>{step.linkLabel}</Link>
                </Button>
              </div>
            </li>
          ))}
        </ol>
      </CardContent>
    </Card>
  );
}

export function OwnerSetupGuide() {
  const { locale } = useI18n();
  const copy = PANEL_COPY[locale] ?? PANEL_COPY.en;
  const role = useUserRole();
  const restaurantId = useSelectedRestaurantId();
  const enabled = role === "OWNER" && Boolean(restaurantId);
  const [dismissed, setDismissed] = useState(false);
  const reopenRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!restaurantId) {
      setDismissed(false);
      return;
    }
    setDismissed(window.localStorage.getItem(setupGuideDismissKey(restaurantId)) === "1");
  }, [restaurantId]);

  const query = useQuery({
    queryKey: ["onboarding-guide", restaurantId],
    queryFn: () => getOnboardingGuide(restaurantId!),
    enabled
  });

  if (!enabled) {
    return null;
  }

  const dismiss = () => {
    if (restaurantId) {
      window.localStorage.setItem(setupGuideDismissKey(restaurantId), "1");
    }
    setDismissed(true);
    window.setTimeout(() => reopenRef.current?.focus(), 0);
  };

  const reopen = () => {
    if (restaurantId) {
      window.localStorage.removeItem(setupGuideDismissKey(restaurantId));
    }
    setDismissed(false);
  };

  if (dismissed) {
    return (
      <div>
        <Button ref={reopenRef} type="button" variant="outline" size="sm" onClick={reopen}>
          {copy.reopen}
        </Button>
      </div>
    );
  }

  if (query.isLoading) {
    return <p className="text-sm text-muted-foreground" role="status">{copy.loading}</p>;
  }

  if (query.isError || !query.data) {
    return (
      <div className="space-y-2" role="alert">
        <p className="text-sm text-destructive">{copy.error}</p>
        <Button type="button" variant="outline" size="sm" onClick={() => void query.refetch()}>
          {copy.retry}
        </Button>
      </div>
    );
  }

  return <SetupGuideCard status={query.data} onDismiss={dismiss} />;
}
