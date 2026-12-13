import { Link, Navigate } from "react-router-dom";
import { useState } from "react";

import { EMAIL_REGEX, getSignupErrorMessage } from "@/features/auth/register-utils";
import { useAuth } from "@/hooks/use-auth";
import { useI18n } from "@/i18n";
import { resendVerification } from "@/api/auth";
import { showApiError } from "@/lib/toast";
import { LegalLinks } from "@/components/layout/LegalLinks";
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
  const [acceptedTerms, setAcceptedTerms] = useState(false);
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
    if (!acceptedTerms) {
      setError(t("register.termsRequired"));
      return;
    }

    setIsSubmitting(true);
    setError(null);
    try {
      await register({
        email: ownerEmail.trim(),
        password: ownerPassword,
        ownerName: ownerName.trim(),
        ownerPhone: ownerPhone.trim() || undefined,
        acceptedTerms: true
      });
      setPendingEmail(ownerEmail.trim());
    } catch (submitError) {
      setError(getSignupErrorMessage(submitError));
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

        <div className="flex items-start gap-2">
          <input
            id="accept-terms"
            type="checkbox"
            checked={acceptedTerms}
            onChange={(event) => setAcceptedTerms(event.target.checked)}
            className="mt-1 h-4 w-4"
            required
          />
          <label htmlFor="accept-terms" className="text-sm text-muted-foreground">
            {t("register.acceptPrefix")}{" "}
            <Link to="/terms" className="underline underline-offset-4">{t("register.termsLink")}</Link>
            {" "}{t("register.acceptAnd")}{" "}
            <Link to="/privacy" className="underline underline-offset-4">{t("register.privacyLink")}</Link>.
          </label>
        </div>

        <LegalLinks className="flex flex-wrap gap-x-3 gap-y-1 text-xs text-muted-foreground" />

        {error ? (
          <p className="rounded-md border border-destructive/40 bg-destructive/5 px-3 py-2 text-sm text-destructive">
            {error}
          </p>
        ) : null}

        <Button type="button" className="w-full" onClick={() => void handleSubmit()} disabled={isSubmitting || !acceptedTerms}>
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
