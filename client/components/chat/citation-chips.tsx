"use client";

import { Check, ChevronDown, Copy, ExternalLink, FileCode2 } from "lucide-react";
import { useState } from "react";

import type { Citation, Repository } from "@/lib/api";
import { cn } from "@/lib/utils";

export function citationHref(repo: Repository, citation: Citation) {
  const line =
    citation.startLine != null
      ? `#L${citation.startLine}${
          citation.endLine && citation.endLine !== citation.startLine
            ? `-L${citation.endLine}`
            : ""
        }`
      : "";
  return `https://github.com/${repo.fullName}/blob/${repo.defaultBranch}/${citation.filePath}${line}`;
}

export function CitationChips({
  repo,
  citations,
}: {
  repo: Repository;
  citations: Citation[];
}) {
  const [expanded, setExpanded] = useState(false);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);

  if (!citations.length) return null;

  const hasOverflow = citations.length > 3;
  const visible = hasOverflow && !expanded ? citations.slice(0, 3) : citations;

  function copyPath(key: string, text: string) {
    void navigator.clipboard.writeText(text);
    setCopiedKey(key);
    window.setTimeout(() => {
      setCopiedKey((current) => (current === key ? null : current));
    }, 1500);
  }

  return (
    <div className="space-y-1.5 pt-1.5">
      <div className="flex flex-wrap items-center gap-1.5">
        {visible.map((citation, index) => {
          const key = `${citation.filePath}-${index}`;
          const lineLabel =
            citation.startLine != null
              ? `:L${citation.startLine}${
                  citation.endLine != null &&
                  citation.endLine !== citation.startLine
                    ? `-L${citation.endLine}`
                    : ""
                }`
              : "";
          const label = `${citation.filePath}${lineLabel}`;
          const isCopied = copiedKey === key;

          return (
            <div
              key={key}
              className="group/cite inline-flex max-w-full items-center overflow-hidden rounded-md border border-border bg-card text-[11px] text-muted-foreground shadow-xs transition-colors hover:border-zinc-400 dark:hover:border-zinc-600"
            >
              <a
                href={citationHref(repo, citation)}
                target="_blank"
                rel="noreferrer"
                className="inline-flex min-w-0 items-center gap-1.5 px-2 py-1 font-mono transition-colors hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              >
                <FileCode2 className="size-3 shrink-0 text-primary" />
                <span className="truncate">{label}</span>
                <ExternalLink className="size-2.5 shrink-0 opacity-60" />
              </a>
              <button
                type="button"
                onClick={() => copyPath(key, label)}
                aria-label={`Copy ${label}`}
                title="Copy file path"
                className="border-l border-border/70 px-1.5 py-1 text-muted-foreground/70 opacity-70 transition-all hover:bg-muted hover:text-foreground group-hover/cite:opacity-100 focus-visible:opacity-100 focus-visible:outline-none"
              >
                {isCopied ? (
                  <Check className="size-3 text-emerald-500" />
                ) : (
                  <Copy className="size-3" />
                )}
              </button>
            </div>
          );
        })}

        {hasOverflow && (
          <button
            type="button"
            onClick={() => setExpanded((prev) => !prev)}
            className="inline-flex items-center gap-1 rounded-md border border-border bg-background px-2 py-1 text-[11px] font-medium text-muted-foreground shadow-xs transition-colors hover:border-zinc-400 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring dark:hover:border-zinc-600"
          >
            <span>
              {expanded ? "Show fewer" : `+${citations.length - 3} more`}
            </span>
            <ChevronDown
              className={cn(
                "size-3 transition-transform",
                expanded && "rotate-180"
              )}
            />
          </button>
        )}
      </div>
    </div>
  );
}
