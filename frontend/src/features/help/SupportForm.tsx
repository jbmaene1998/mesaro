import { useId, useRef, useState, type FormEvent } from "react";

import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { SUPPORT_CATEGORIES, submitSupportRequest, type SupportCategory } from "@/features/help/supportApi";
import { useI18n } from "@/i18n";

const COPY = {
  en: {
    title: "Contact support",
    intro: "PLACEHOLDER: content from Support",
    subject: "Subject",
    category: "Category",
    message: "Message",
    choose: "Choose a category",
    send: "Send",
    sending: "Sending...",
    sent: "Your message was sent. We added the restaurant id and the app version. Guest details are not included.",
    required: "Fill in the subject, category, and message.",
    failed: "The message could not be sent.",
    categories: {
      GETTING_STARTED: "Getting started",
      BOOKING: "Booking widget",
      RESERVATIONS: "Reservations",
      BILLING: "Billing",
      PRIVACY: "Privacy",
      OTHER: "Other"
    }
  },
  nl: {
    title: "Contact met support",
    intro: "PLACEHOLDER: content from Support",
    subject: "Onderwerp",
    category: "Categorie",
    message: "Bericht",
    choose: "Kies een categorie",
    send: "Versturen",
    sending: "Versturen...",
    sent: "Je bericht is verstuurd. Het restaurant-id en de appversie zijn toegevoegd. Gastgegevens zitten er niet bij.",
    required: "Vul onderwerp, categorie en bericht in.",
    failed: "Het bericht kon niet worden verstuurd.",
    categories: {
      GETTING_STARTED: "Aan de slag",
      BOOKING: "Boekingswidget",
      RESERVATIONS: "Reserveringen",
      BILLING: "Facturatie",
      PRIVACY: "Privacy",
      OTHER: "Overig"
    }
  },
  fr: {
    title: "Contacter le support",
    intro: "PLACEHOLDER: content from Support",
    subject: "Sujet",
    category: "Categorie",
    message: "Message",
    choose: "Choisir une categorie",
    send: "Envoyer",
    sending: "Envoi...",
    sent: "Votre message a ete envoye. L'identifiant du restaurant et la version de l'application ont ete ajoutes. Les donnees des clients ne sont pas jointes.",
    required: "Indiquez le sujet, la categorie et le message.",
    failed: "Le message n'a pas pu etre envoye.",
    categories: {
      GETTING_STARTED: "Pour commencer",
      BOOKING: "Widget de reservation",
      RESERVATIONS: "Reservations",
      BILLING: "Facturation",
      PRIVACY: "Confidentialite",
      OTHER: "Autre"
    }
  },
  es: {
    title: "Contactar con soporte",
    intro: "PLACEHOLDER: content from Support",
    subject: "Asunto",
    category: "Categoria",
    message: "Mensaje",
    choose: "Elige una categoria",
    send: "Enviar",
    sending: "Enviando...",
    sent: "Tu mensaje se ha enviado. Se anadieron el id del restaurante y la version de la aplicacion. No se adjuntan datos de clientes.",
    required: "Completa el asunto, la categoria y el mensaje.",
    failed: "No se pudo enviar el mensaje.",
    categories: {
      GETTING_STARTED: "Primeros pasos",
      BOOKING: "Widget de reservas",
      RESERVATIONS: "Reservas",
      BILLING: "Facturacion",
      PRIVACY: "Privacidad",
      OTHER: "Otro"
    }
  }
} as const;

function errorMessage(error: unknown, fallback: string) {
  if (typeof error === "object" && error !== null && "message" in error && typeof error.message === "string") {
    return error.message;
  }
  return fallback;
}

export function SupportForm() {
  const { locale } = useI18n();
  const copy = COPY[locale] ?? COPY.en;
  const subjectId = useId();
  const categoryId = useId();
  const messageId = useId();
  const statusRef = useRef<HTMLParagraphElement>(null);
  const [subject, setSubject] = useState("");
  const [category, setCategory] = useState<SupportCategory | "">("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);
  const [pending, setPending] = useState(false);

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (!subject.trim() || !category || !message.trim()) {
      setError(copy.required);
      setSent(false);
      return;
    }
    setPending(true);
    setError(null);
    try {
      await submitSupportRequest({
        subject: subject.trim(),
        category,
        message: message.trim()
      });
      setSent(true);
      setSubject("");
      setCategory("");
      setMessage("");
      window.setTimeout(() => statusRef.current?.focus(), 0);
    } catch (submitError) {
      setSent(false);
      setError(errorMessage(submitError, copy.failed));
    } finally {
      setPending(false);
    }
  };

  return (
    <section aria-labelledby="support-form-title" className="space-y-4 rounded-xl border bg-card p-6 text-card-foreground">
      <div className="space-y-1">
        <h2 id="support-form-title" className="text-lg font-semibold">{copy.title}</h2>
        <p className="text-sm text-muted-foreground">{copy.intro}</p>
      </div>
      {sent ? (
        <p ref={statusRef} tabIndex={-1} role="status" className="rounded-md border border-border bg-muted px-3 py-2 text-sm outline-none focus-visible:ring-1 focus-visible:ring-ring">
          {copy.sent}
        </p>
      ) : null}
      <form className="space-y-4" onSubmit={(event) => void onSubmit(event)} noValidate>
        <div className="space-y-1">
          <label htmlFor={subjectId} className="text-sm font-medium">{copy.subject}</label>
          <Input
            id={subjectId}
            value={subject}
            maxLength={160}
            onChange={(event) => setSubject(event.target.value)}
            autoComplete="off"
            aria-invalid={error && !subject.trim() ? true : undefined}
          />
        </div>
        <div className="space-y-1">
          <label htmlFor={categoryId} className="text-sm font-medium">{copy.category}</label>
          <select
            id={categoryId}
            value={category}
            onChange={(event) => setCategory(event.target.value as SupportCategory | "")}
            className="flex h-11 w-full rounded-md border border-input bg-background px-3 text-sm focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring md:h-9"
            aria-invalid={error && !category ? true : undefined}
          >
            <option value="">{copy.choose}</option>
            {SUPPORT_CATEGORIES.map((item) => (
              <option key={item} value={item}>{copy.categories[item]}</option>
            ))}
          </select>
        </div>
        <div className="space-y-1">
          <label htmlFor={messageId} className="text-sm font-medium">{copy.message}</label>
          <textarea
            id={messageId}
            value={message}
            maxLength={4000}
            rows={6}
            onChange={(event) => setMessage(event.target.value)}
            className="w-full rounded-md border border-input bg-background px-3 py-2 text-sm focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring"
            aria-invalid={error && !message.trim() ? true : undefined}
          />
        </div>
        {error ? <p role="alert" className="text-sm text-destructive">{error}</p> : null}
        <Button type="submit" disabled={pending}>{pending ? copy.sending : copy.send}</Button>
      </form>
    </section>
  );
}
