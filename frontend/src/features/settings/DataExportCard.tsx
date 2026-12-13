import { useState } from "react";

import { apiClient } from "@/api/client";
import { Button } from "@/components/ui/button";
import { useI18n } from "@/i18n";

const COPY = {
  en: {
    title: "Download restaurant data",
    body: "Export reservations and guests for this restaurant as CSV. Only an owner of this restaurant can download it.",
    reservations: "Reservations CSV",
    guests: "Guests CSV",
    failed: "The export could not be downloaded."
  },
  nl: {
    title: "Restaurantgegevens downloaden",
    body: "Exporteer reserveringen en gasten van dit restaurant als CSV. Alleen een eigenaar van dit restaurant kan dit downloaden.",
    reservations: "Reserveringen CSV",
    guests: "Gasten CSV",
    failed: "De export kon niet worden gedownload."
  },
  fr: {
    title: "Telecharger les donnees du restaurant",
    body: "Exportez les reservations et les clients de ce restaurant en CSV. Seul un proprietaire de ce restaurant peut les telecharger.",
    reservations: "Reservations CSV",
    guests: "Clients CSV",
    failed: "L'export n'a pas pu etre telecharge."
  },
  es: {
    title: "Descargar datos del restaurante",
    body: "Exporta las reservas y los clientes de este restaurante en CSV. Solo un propietario de este restaurante puede descargarlos.",
    reservations: "Reservas CSV",
    guests: "Clientes CSV",
    failed: "No se pudo descargar la exportacion."
  }
} as const;

async function downloadCsv(restaurantId: string, kind: "reservations" | "guests") {
  const response = await apiClient.get<Blob>(`/restaurants/${restaurantId}/exports/${kind}`, {
    responseType: "blob"
  });
  const url = URL.createObjectURL(response.data);
  const link = document.createElement("a");
  link.href = url;
  link.download = `${kind}.csv`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export function DataExportCard({ restaurantId }: { restaurantId: string }) {
  const { locale } = useI18n();
  const copy = COPY[locale] ?? COPY.en;
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState<"reservations" | "guests" | null>(null);

  const download = async (kind: "reservations" | "guests") => {
    setError(null);
    setPending(kind);
    try {
      await downloadCsv(restaurantId, kind);
    } catch {
      setError(copy.failed);
    } finally {
      setPending(null);
    }
  };

  return (
    <section className="space-y-3 rounded-md border p-4">
      <h2 className="text-base font-medium">{copy.title}</h2>
      <p className="text-sm text-muted-foreground">{copy.body}</p>
      <div className="flex flex-wrap gap-2">
        <Button type="button" variant="outline" disabled={pending !== null} onClick={() => void download("reservations")}>
          {copy.reservations}
        </Button>
        <Button type="button" variant="outline" disabled={pending !== null} onClick={() => void download("guests")}>
          {copy.guests}
        </Button>
      </div>
      {error ? <p className="text-sm text-destructive">{error}</p> : null}
    </section>
  );
}
