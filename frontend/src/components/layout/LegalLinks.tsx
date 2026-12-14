import { Link } from "react-router-dom";

import { useI18n } from "@/i18n";

const LINKS = [
  ["/privacy", "marketing.privacy"],
  ["/terms", "marketing.terms"],
  ["/dpa", "marketing.dpa"],
  ["/cookies", "marketing.cookies"],
  ["/legal", "marketing.legalNotice"]
] as const;

export function LegalLinks({ className }: { className?: string }) {
  const { t } = useI18n();

  return (
    <nav aria-label={t("marketing.legalNav")} className={className}>
      {LINKS.map(([to, key]) => (
        <Link key={to} to={to} className="underline underline-offset-2 hover:text-foreground">
          {t(key)}
        </Link>
      ))}
    </nav>
  );
}
