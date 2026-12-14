import { Link, useParams } from "react-router-dom";

import { SupportForm } from "@/features/help/SupportForm";
import {
  HELP_ARTICLE_IDS,
  articleTitle,
  getHelpArticle,
  isHelpArticleId
} from "@/features/help/helpContent";
import { renderMarkdown } from "@/features/help/renderMarkdown";
import { useI18n } from "@/i18n";

const COPY = {
  en: { title: "Help", nav: "Help topics", missing: "This article is not available.", fallback: "This language is not in the support kit yet. Showing the English article." },
  nl: { title: "Hulp", nav: "Help-onderwerpen", missing: "Dit artikel is niet beschikbaar.", fallback: "Deze taal staat nog niet in de supportkit. Het Engelse artikel wordt getoond." },
  fr: { title: "Aide", nav: "Sujets d'aide", missing: "Cet article n'est pas disponible.", fallback: "Cette langue n'est pas encore dans le kit support. L'article anglais est affiche." },
  es: { title: "Ayuda", nav: "Temas de ayuda", missing: "Este articulo no esta disponible.", fallback: "Este idioma aun no esta en el kit de soporte. Se muestra el articulo en ingles." }
} as const;

export function HelpPage() {
  const { locale } = useI18n();
  const copy = COPY[locale] ?? COPY.en;
  const params = useParams();
  const requested = params.articleId && isHelpArticleId(params.articleId) ? params.articleId : HELP_ARTICLE_IDS[0];
  const article = getHelpArticle(locale, requested);

  return (
    <div className="mx-auto grid max-w-5xl gap-6 lg:grid-cols-[16rem_1fr]">
      <nav aria-label={copy.nav} className="space-y-1">
        <h1 className="px-3 text-lg font-semibold">{copy.title}</h1>
        <ul className="space-y-1">
          {HELP_ARTICLE_IDS.map((id) => {
            const candidate = getHelpArticle(locale, id);
            const label = candidate ? articleTitle(candidate.markdown, id) : id;
            const current = id === requested;
            return (
              <li key={id}>
                <Link
                  to={`/help/${id}`}
                  aria-current={current ? "page" : undefined}
                  className={`block rounded-md px-3 py-2 text-sm focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring ${
                    current ? "bg-primary text-primary-foreground" : "text-foreground hover:bg-muted"
                  }`}
                >
                  {label}
                </Link>
              </li>
            );
          })}
        </ul>
      </nav>
      <div className="space-y-8">
        {article ? (
          <article className="space-y-4" aria-label={articleTitle(article.markdown, requested)}>
            {article.fellBack ? <p className="text-sm text-muted-foreground">{copy.fallback}</p> : null}
            <div className="space-y-3">
              {renderMarkdown(article.markdown)}
            </div>
          </article>
        ) : (
          <p role="alert" className="text-sm text-destructive">{copy.missing}</p>
        )}
        <SupportForm />
      </div>
    </div>
  );
}
