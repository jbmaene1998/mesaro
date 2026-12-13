import type { ReactNode } from "react";
import { Link } from "react-router-dom";

const LINK_PATTERN = /\[([^\]]+)\]\(([^)]+)\)/g;

function renderInline(text: string, keyPrefix: string): ReactNode[] {
  const nodes: ReactNode[] = [];
  let last = 0;
  let index = 0;
  for (const match of text.matchAll(LINK_PATTERN)) {
    const start = match.index ?? 0;
    if (start > last) {
      nodes.push(text.slice(last, start));
    }
    const label = match[1];
    const href = match[2];
    if (href.startsWith("/") && !href.startsWith("//")) {
      nodes.push(
        <Link key={`${keyPrefix}-link-${index}`} to={href} className="underline underline-offset-2">
          {label}
        </Link>
      );
    } else if (href.startsWith("https://") || href.startsWith("mailto:")) {
      nodes.push(
        <a key={`${keyPrefix}-link-${index}`} href={href} className="underline underline-offset-2">
          {label}
        </a>
      );
    } else {
      nodes.push(match[0]);
    }
    last = start + match[0].length;
    index += 1;
  }
  if (last < text.length) {
    nodes.push(text.slice(last));
  }
  return nodes;
}

export function renderLegalMarkdown(markdown: string): ReactNode[] {
  const blocks = markdown.replace(/\r\n/g, "\n").trim().split(/\n{2,}/);
  return blocks.map((block, index) => {
    const key = `block-${index}`;
    const lines = block.split("\n");
    if (lines.every((line) => line.startsWith("- "))) {
      return (
        <ul key={key} className="list-disc space-y-1 pl-5">
          {lines.map((line, lineIndex) => (
            <li key={`${key}-${lineIndex}`}>{renderInline(line.slice(2), `${key}-${lineIndex}`)}</li>
          ))}
        </ul>
      );
    }
    const heading = /^(#{1,3})\s+(.*)$/.exec(lines[0]);
    if (heading && lines.length === 1) {
      const level = heading[1].length;
      const content = renderInline(heading[2], key);
      if (level === 1) {
        return <h1 key={key} className="text-3xl font-semibold tracking-tight">{content}</h1>;
      }
      if (level === 2) {
        return <h2 key={key} className="text-xl font-semibold">{content}</h2>;
      }
      return <h3 key={key} className="text-lg font-semibold">{content}</h3>;
    }
    return <p key={key}>{renderInline(block.replace(/\n/g, " "), key)}</p>;
  });
}
