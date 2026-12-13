import { isAxiosError } from "axios";

export const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const EU_VAT_PATTERN =
  /^(ATU\d{8}|BE[01]\d{9}|BG\d{9,10}|CY\d{8}[A-Z]|CZ\d{8,10}|DE\d{9}|DK\d{8}|EE\d{9}|EL\d{9}|ES[A-Z0-9]\d{7}[A-Z0-9]|FI\d{8}|FR[A-Z0-9]{2}\d{9}|HR\d{11}|HU\d{8}|IE\d{7}[A-Z]{1,2}|IE\d[A-Z]\d{5}[A-Z]|IT\d{11}|LT(\d{9}|\d{12})|LU\d{8}|LV\d{11}|MT\d{8}|NL\d{9}B\d{2}|PL\d{10}|PT\d{9}|RO\d{2,10}|SE\d{12}|SI\d{8}|SK\d{10})$/;

export function normalizeVatNumber(raw: string) {
  const compact = raw.toUpperCase().replace(/[\s.-]/g, "");
  if (compact.startsWith("GR") && compact.length > 2) {
    return `EL${compact.slice(2)}`;
  }
  return compact;
}

export function isEuVatNumber(raw: string) {
  return EU_VAT_PATTERN.test(normalizeVatNumber(raw));
}

export function guessTimezone() {
  return Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC";
}

export function sanitizeSlug(raw: string) {
  return raw
    .toLowerCase()
    .trim()
    .replace(/[^a-z0-9\s-]/g, "")
    .replace(/\s+/g, "-")
    .replace(/-+/g, "-")
    .replace(/^-|-$/g, "")
    .slice(0, 50);
}

export function getSignupErrorMessage(error: unknown) {
  if (isAxiosError(error)) {
    if (!error.response) {
      return "Could not reach the server. Check your connection (and that the staging certificate is trusted), then try again.";
    }
    if (error.response.status === 409) {
      const field = (error.response.data as { error?: { field?: string } })?.error?.field;
      if (field === "email") {
        return "An account with this email already exists.";
      }
      if (field === "restaurantSlug") {
        return "This booking URL slug is already taken. Please choose another.";
      }
      return "Account setup conflict. Please review your details.";
    }
  }

  if (typeof error === "object" && error !== null && "status" in error) {
    const status = (error as { status?: number }).status;
    if (status === 0) {
      return "Could not reach the server. Check your connection (and that the staging certificate is trusted), then try again.";
    }
    if (status === 409) {
      const field = (error as { field?: string }).field;
      if (field === "email") {
        return "An account with this email already exists.";
      }
      if (field === "restaurantSlug") {
        return "This booking URL slug is already taken. Please choose another.";
      }
      return "Account setup conflict. Please review your details.";
    }
  }

  return "We couldn't create your account right now. Please try again.";
}

