"use client";

import { ChevronDown, ExternalLink, FileCode2 } from "lucide-react";
import { useState } from "react";

import { Badge } from "@/components/ui/badge";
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

  if (!citations.length) return null;

  const hasOverflow = citations.length > 3;
  const visible = hasOverflow && !expanded ? citations.slice(0, 3) : citations;

  return (
    <div className="space-y-1.5 pt-1">
      <div className="flex flex-wrap items-center gap-1.5">
        {visible.map((citation, index) => (
          <Badge
            key={`${citation.filePath}-${index}`}
            variant="outline"
            render={
              <a
                href={citationHref(repo, citation)}
                target="_blank"
                rel="noreferrer"
              />
            }
            className="max-w-full gap-1.5 border-border/80 bg-muted/40 px-2 py-0.5 font-mono text-[11px] font-normal text-muted-foreground transition-colors hover:border-foreground/30 hover:bg-muted hover:text-foreground"
          >
            <FileCode2 className="size-3 shrink-0 text-primary" />
            <span className="truncate">
              {citation.filePath}
              {citation.startLine != null ? `:${citation.startLine}` : ""}
            </span>
            <ExternalLink className="size-2.5 shrink-0 opacity-60" />
          </Badge>
        ))}

        {hasOverflow && (
          <button
            type="button"
            onClick={() => setExpanded((prev) => !prev)}
            className="inline-flex items-center gap-1 rounded-md border border-border/70 bg-background px-2 py-0.5 text-[11px] font-medium text-muted-foreground transition-colors hover:border-foreground/25 hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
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
