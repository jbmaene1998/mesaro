import { Link, Navigate } from "react-router-dom";
import { useState } from "react";

import { EMAIL_REGEX, getSignupErrorMessage } from "@/features/auth/register-utils";
import { useAuth } from "@/hooks/use-auth";
import { useI18n } from "@/i18n";
import { resendVerification } from "@/api/auth";
import { showApiError } from "@/lib/toast";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";

export function RegisterPage() {
  const { t } = useI18n();
  const { isAuthenticated, restaurants, register } = useAuth();
  const [ownerName, setOwnerName] = useState("");
  const [ownerEmail, setOwnerEmail] = useState("");
  const [ownerPassword, setOwnerPassword] = useState("");
  const [ownerPhone, setOwnerPhone] = useState("");
  const [billingCountry, setBillingCountry] = useState("");
  const [vatNumber, setVatNumber] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [pendingEmail, setPendingEmail] = useState<string | null>(null);
  const [resendState, setResendState] = useState<"idle" | "sending" | "sent">("idle");

  if (isAuthenticated) {
    return <Navigate to={restaurants.length === 0 ? "/onboarding" : "/dashboard"} replace />;
  }

  const handleResend = async () => {
    if (!pendingEmail) {
      return;
    }
    setResendState("sending");
    try {
      await resendVerification(pendingEmail);
      setResendState("sent");
    } catch (resendError) {
      setResendState("idle");
      showApiError(resendError);
    }
  };

  if (pendingEmail) {
    return (
      <Card>
        <CardHeader>
          <CardTitle>{t("register.checkEmailTitle")}</CardTitle>
          <CardDescription>
            {t("register.checkEmailBody")} <span className="font-medium text-foreground">{pendingEmail}</span>
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <p className="text-sm text-muted-foreground">{t("register.checkEmailDetail")}</p>
          <Button type="button" className="w-full" onClick={() => void handleResend()} disabled={resendState === "sending"}>
            {resendState === "sending"
              ? t("register.resendingVerification")
              : resendState === "sent"
                ? t("register.verificationResent")
                : t("register.resendVerification")}
          </Button>
          <p className="text-xs text-muted-foreground">
            <Link to="/login" className="underline underline-offset-4">{t("register.logInHere")}</Link>
          </p>
        </CardContent>
      </Card>
    );
  }

  const handleSubmit = async () => {
    if (!ownerName.trim()) {
      setError(t("register.ownerNameValidation"));
      return;
    }
    if (!EMAIL_REGEX.test(ownerEmail.trim())) {
      setError(t("register.emailValidation"));
      return;
    }
    if (ownerPassword.length < 8) {
      setError(t("register.passwordValidation"));
      return;
    }
    if (billingCountry.trim().length !== 2 || !vatNumber.trim()) {
      setError(t("register.vatRequired"));
      return;
    }

    setIsSubmitting(true);
    setError(null);
    try {
      const country = billingCountry.trim().toUpperCase();
      await register({
        email: ownerEmail.trim(),
        password: ownerPassword,
        ownerName: ownerName.trim(),
        ownerPhone: ownerPhone.trim() || undefined,
        billingCountry: country || undefined,
        vatNumber: vatNumber.trim() || undefined
      });
      setPendingEmail(ownerEmail.trim());
    } catch (submitError) {
      const code = typeof submitError === "object" && submitError !== null && "code" in submitError
        ? String((submitError as { code?: string }).code)
        : "";
      if (code === "VIES_UNAVAILABLE") {
        setError(t("register.viesUnavailable"));
      } else if (code === "VAT_INVALID") {
        setError(t("register.vatInvalid"));
      } else {
        setError(getSignupErrorMessage(submitError));
      }
      showApiError(submitError);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t("register.title")}</CardTitle>
        <CardDescription>{t("register.subtitle")}</CardDescription>
        <p className="text-sm text-muted-foreground">{t("register.priceLine")}</p>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="space-y-1">
          <label htmlFor="owner-name" className="text-sm font-medium">{t("register.yourName")}</label>
          <Input
            id="owner-name"
            value={ownerName}
            onChange={(event) => setOwnerName(event.target.value)}
            placeholder={t("register.ownerNamePlaceholder")}
          />
        </div>
        <div className="space-y-1">
          <label htmlFor="owner-email" className="text-sm font-medium">{t("register.workEmail")}</label>
          <Input
            id="owner-email"
            type="email"
            autoComplete="email"
            value={ownerEmail}
            onChange={(event) => setOwnerEmail(event.target.value)}
            placeholder={t("register.workEmailPlaceholder")}
          />
        </div>
        <div className="space-y-1">
          <label htmlFor="owner-password" className="text-sm font-medium">{t("register.password")}</label>
          <Input
            id="owner-password"
            type="password"
            autoComplete="new-password"
            value={ownerPassword}
            onChange={(event) => setOwnerPassword(event.target.value)}
            placeholder={t("register.minimumEightCharacters")}
          />
        </div>
        <div className="space-y-1">
          <label htmlFor="owner-phone" className="text-sm font-medium">{t("register.phoneOptional")}</label>
          <Input
            id="owner-phone"
            value={ownerPhone}
            onChange={(event) => setOwnerPhone(event.target.value)}
            placeholder={t("register.phonePlaceholder")}
          />
        </div>
        <div className="space-y-1">
          <label htmlFor="billing-country" className="text-sm font-medium">{t("register.billingCountry")}</label>
          <Input
            id="billing-country"
            value={billingCountry}
            maxLength={2}
            onChange={(event) => setBillingCountry(event.target.value.toUpperCase())}
            placeholder="ES"
          />
        </div>
        <div className="space-y-1">
          <label htmlFor="vat-number" className="text-sm font-medium">{t("register.vatNumber")}</label>
          <Input
            id="vat-number"
            value={vatNumber}
            onChange={(event) => setVatNumber(event.target.value)}
            placeholder="BE0123456749"
          />
          <p className="text-xs text-muted-foreground">{t("register.vatHint")}</p>
        </div>

        {error ? (
          <p className="rounded-md border border-destructive/40 bg-destructive/5 px-3 py-2 text-sm text-destructive">
            {error}
          </p>
        ) : null}

        <Button type="button" className="w-full" onClick={() => void handleSubmit()} disabled={isSubmitting}>
          {isSubmitting ? t("register.creatingAccount") : t("register.createAccount")}
        </Button>

        <p className="text-xs text-muted-foreground">
          {t("register.alreadyInvited")}{" "}
          <Link to="/login" className="underline underline-offset-4">{t("register.logInHere")}</Link>.
        </p>
      </CardContent>
    </Card>
  );
}
