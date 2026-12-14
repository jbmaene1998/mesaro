import type { SupportedLocale } from "@/i18n";

export interface OnboardingGuideStatus {
  vatVerified: boolean;
  emailVerified: boolean;
  shiftsConfigured: boolean;
  tablesConfigured: boolean;
  bookingSurfaceSeen: boolean;
  testBookingRecorded: boolean;
  restaurantSlug: string;
  bookingEnabled: boolean;
}

export interface SetupGuideStep {
  id: "vat" | "email" | "shifts" | "tables" | "booking" | "test-booking";
  title: string;
  help: string;
  linkLabel: string;
  linkTo: string;
  complete: boolean;
}

const COPY = {
  en: {
    vatTitle: "Sign up with a verified VAT number",
    vatHelp: "PLACEHOLDER: content from Support",
    vatLink: "Add VAT number",
    emailTitle: "Verify your email",
    emailHelp: "PLACEHOLDER: content from Support",
    emailLink: "View account",
    shiftsTitle: "Opening hours and shifts",
    shiftsHelp: "Shifts: days, start/end, last reservation time, max covers, slot duration.",
    shiftsLink: "Edit shifts",
    tablesTitle: "Tables and capacity",
    tablesHelp: "Tables: label + seats + area; use a template then adjust; optional combinations for big parties.",
    tablesLink: "Edit tables",
    bookingTitle: "Embed the widget or share the booking link",
    bookingHelp: "Share link: open [APP_DOMAIN]/r/slug and copy the one-line embed for the restaurant's website.",
    bookingLink: "Open booking share settings",
    testTitle: "Make a test booking",
    testHelp: "Make a test booking on the public page; confirmation email arrives (with calendar file) and the booking appears on the Dashboard.",
    testLink: "Open booking page",
    testLinkSettings: "Turn on online booking"
  },
  nl: {
    vatTitle: "Aanmelden met een gecontroleerd btw-nummer",
    vatHelp: "PLACEHOLDER: content from Support",
    vatLink: "Btw-nummer toevoegen",
    emailTitle: "E-mail bevestigen",
    emailHelp: "PLACEHOLDER: content from Support",
    emailLink: "Account bekijken",
    shiftsTitle: "Openingsuren en shifts",
    shiftsHelp: "Shifts: days, start/end, last reservation time, max covers, slot duration.",
    shiftsLink: "Shifts bewerken",
    tablesTitle: "Tafels en capaciteit",
    tablesHelp: "Tables: label + seats + area; use a template then adjust; optional combinations for big parties.",
    tablesLink: "Tafels bewerken",
    bookingTitle: "Widget insluiten of boekingslink delen",
    bookingHelp: "Share link: open [APP_DOMAIN]/r/slug and copy the one-line embed for the restaurant's website.",
    bookingLink: "Deelinstellingen openen",
    testTitle: "Een testboeking maken",
    testHelp: "Make a test booking on the public page; confirmation email arrives (with calendar file) and the booking appears on the Dashboard.",
    testLink: "Boekingspagina openen",
    testLinkSettings: "Online boeking aanzetten"
  },
  fr: {
    vatTitle: "Inscription avec un numero de TVA verifie",
    vatHelp: "PLACEHOLDER: content from Support",
    vatLink: "Ajouter le numero de TVA",
    emailTitle: "Verifier l'e-mail",
    emailHelp: "PLACEHOLDER: content from Support",
    emailLink: "Voir le compte",
    shiftsTitle: "Horaires et services",
    shiftsHelp: "Shifts: days, start/end, last reservation time, max covers, slot duration.",
    shiftsLink: "Modifier les services",
    tablesTitle: "Tables et capacite",
    tablesHelp: "Tables: label + seats + area; use a template then adjust; optional combinations for big parties.",
    tablesLink: "Modifier les tables",
    bookingTitle: "Integrer le widget ou partager le lien",
    bookingHelp: "Share link: open [APP_DOMAIN]/r/slug and copy the one-line embed for the restaurant's website.",
    bookingLink: "Ouvrir le partage",
    testTitle: "Faire une reservation test",
    testHelp: "Make a test booking on the public page; confirmation email arrives (with calendar file) and the booking appears on the Dashboard.",
    testLink: "Ouvrir la page de reservation",
    testLinkSettings: "Activer la reservation en ligne"
  },
  es: {
    vatTitle: "Registro con un numero de IVA verificado",
    vatHelp: "PLACEHOLDER: content from Support",
    vatLink: "Anadir numero de IVA",
    emailTitle: "Verificar el correo",
    emailHelp: "PLACEHOLDER: content from Support",
    emailLink: "Ver la cuenta",
    shiftsTitle: "Horario y turnos",
    shiftsHelp: "Shifts: days, start/end, last reservation time, max covers, slot duration.",
    shiftsLink: "Editar turnos",
    tablesTitle: "Mesas y capacidad",
    tablesHelp: "Tables: label + seats + area; use a template then adjust; optional combinations for big parties.",
    tablesLink: "Editar mesas",
    bookingTitle: "Insertar el widget o compartir el enlace",
    bookingHelp: "Share link: open [APP_DOMAIN]/r/slug and copy the one-line embed for the restaurant's website.",
    bookingLink: "Abrir ajustes para compartir",
    testTitle: "Hacer una reserva de prueba",
    testHelp: "Make a test booking on the public page; confirmation email arrives (with calendar file) and the booking appears on the Dashboard.",
    testLink: "Abrir la pagina de reservas",
    testLinkSettings: "Activar reservas online"
  }
} as const;

export function buildSetupGuideSteps(status: OnboardingGuideStatus, locale: SupportedLocale): SetupGuideStep[] {
  const copy = COPY[locale] ?? COPY.en;
  const testLink = status.bookingEnabled && status.restaurantSlug
    ? `/r/${status.restaurantSlug}`
    : "/settings";
  return [
    {
      id: "vat",
      title: copy.vatTitle,
      help: copy.vatHelp,
      linkLabel: copy.vatLink,
      linkTo: "/settings/billing",
      complete: status.vatVerified
    },
    {
      id: "email",
      title: copy.emailTitle,
      help: copy.emailHelp,
      linkLabel: copy.emailLink,
      linkTo: "/account#account-email",
      complete: status.emailVerified
    },
    {
      id: "shifts",
      title: copy.shiftsTitle,
      help: copy.shiftsHelp,
      linkLabel: copy.shiftsLink,
      linkTo: "/shifts",
      complete: status.shiftsConfigured
    },
    {
      id: "tables",
      title: copy.tablesTitle,
      help: copy.tablesHelp,
      linkLabel: copy.tablesLink,
      linkTo: "/tables",
      complete: status.tablesConfigured
    },
    {
      id: "booking",
      title: copy.bookingTitle,
      help: copy.bookingHelp,
      linkLabel: copy.bookingLink,
      linkTo: "/settings#booking-share",
      complete: status.bookingSurfaceSeen
    },
    {
      id: "test-booking",
      title: copy.testTitle,
      help: copy.testHelp,
      linkLabel: status.bookingEnabled ? copy.testLink : copy.testLinkSettings,
      linkTo: testLink,
      complete: status.testBookingRecorded
    }
  ];
}

export function setupGuideDismissKey(restaurantId: string) {
  return `mesaro.setupGuide.dismissed.${restaurantId}`;
}
