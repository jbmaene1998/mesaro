import type { ReactNode } from "react";

function safeHref(url: string) {
  const trimmed = url.trim();
  if (trimmed.startsWith("/") && !trimmed.startsWith("//")) {
    return trimmed;
  }
  if (/^https?:\/\//i.test(trimmed) || /^mailto:/i.test(trimmed)) {
    return trimmed;
  }
  return null;
}

function renderInline(text: string, keyPrefix: string): ReactNode[] {
  const pattern = /(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\))/g;
  const nodes: ReactNode[] = [];
  let last = 0;
  let match: RegExpExecArray | null;
  let index = 0;
  while ((match = pattern.exec(text)) !== null) {
    if (match.index > last) {
      nodes.push(text.slice(last, match.index));
    }
    const token = match[0];
    const key = `${keyPrefix}-${index}`;
    index += 1;
    if (token.startsWith("**")) {
      nodes.push(<strong key={key}>{token.slice(2, -2)}</strong>);
    } else if (token.startsWith("`")) {
      nodes.push(
        <code key={key} className="rounded bg-muted px-1 py-0.5 text-[0.9em]">
          {token.slice(1, -1)}
        </code>
      );
    } else {
      const link = /^\[([^\]]+)\]\(([^)]+)\)$/.exec(token);
      const href = link ? safeHref(link[2]) : null;
      if (link && href) {
        const external = /^https?:/i.test(href);
        nodes.push(
          <a
            key={key}
            href={href}
            className="underline underline-offset-4"
            {...(external ? { target: "_blank", rel: "noreferrer" } : {})}
          >
            {link[1]}
          </a>
        );
      } else {
        nodes.push(token);
      }
    }
    last = match.index + token.length;
  }
  if (last < text.length) {
    nodes.push(text.slice(last));
  }
  return nodes;
}

export function renderMarkdown(source: string): ReactNode[] {
  const lines = source
    .replace(/\r\n/g, "\n")
    .split("\n")
    .filter((line) => !line.trim().startsWith("<!--"));
  const blocks: ReactNode[] = [];
  let paragraph: string[] = [];
  let list: string[] = [];
  let index = 0;

  const flushParagraph = () => {
    if (paragraph.length === 0) {
      return;
    }
    const text = paragraph.join(" ").trim();
    paragraph = [];
    if (!text) {
      return;
    }
    const key = `p-${index}`;
    index += 1;
    blocks.push(
      <p key={key} className="text-sm leading-6 text-foreground">
        {renderInline(text, key)}
      </p>
    );
  };

  const flushList = () => {
    if (list.length === 0) {
      return;
    }
    const items = list;
    list = [];
    const key = `ul-${index}`;
    index += 1;
    blocks.push(
      <ul key={key} className="list-disc space-y-1 pl-5 text-sm leading-6">
        {items.map((item, itemIndex) => (
          <li key={`${key}-${itemIndex}`}>{renderInline(item, `${key}-${itemIndex}`)}</li>
        ))}
      </ul>
    );
  };

  for (const rawLine of lines) {
    const line = rawLine.trim();
    if (!line) {
      flushParagraph();
      flushList();
      continue;
    }
    if (line.startsWith("#")) {
      flushParagraph();
      flushList();
      const level = line.match(/^#+/)?.[0].length ?? 1;
      const text = line.replace(/^#+\s*/, "");
      const key = `h-${index}`;
      index += 1;
      const className = level <= 1 ? "text-2xl font-semibold tracking-tight" : "text-lg font-semibold";
      const content = renderInline(text, key);
      if (level <= 1) {
        blocks.push(<h2 key={key} className={className}>{content}</h2>);
      } else if (level === 2) {
        blocks.push(<h3 key={key} className={className}>{content}</h3>);
      } else {
        blocks.push(<h4 key={key} className={className}>{content}</h4>);
      }
      continue;
    }
    if (line.startsWith("> ")) {
      flushParagraph();
      flushList();
      const key = `q-${index}`;
      index += 1;
      blocks.push(
        <blockquote key={key} className="border-l-2 border-border pl-3 text-sm text-muted-foreground">
          {renderInline(line.slice(2), key)}
        </blockquote>
      );
      continue;
    }
    if (line.startsWith("- ")) {
      flushParagraph();
      list.push(line.slice(2));
      continue;
    }
    flushList();
    paragraph.push(line);
  }
  flushParagraph();
  flushList();
  return blocks;
}
