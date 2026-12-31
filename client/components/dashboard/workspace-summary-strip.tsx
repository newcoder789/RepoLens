"use client";

import { Code2, Database, FolderGit2, Layers } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Skeleton } from "@/components/ui/skeleton";
import type { Repository } from "@/lib/api";

export function WorkspaceSummaryStrip({
  repos,
  isLoading,
}: {
  repos: Repository[] | undefined;
  isLoading: boolean;
}) {
  if (isLoading) {
    return (
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        {Array.from({ length: 4 }).map((_, i) => (
          <Skeleton key={i} className="h-22 rounded-xl" />
        ))}
      </div>
    );
  }

  const list = repos ?? [];
  const totalRepos = list.length;
  const readyRepos = list.filter((r) => r.indexStatus === "READY");
  const totalChunks = readyRepos.reduce((sum, r) => sum + (r.chunkCount || 0), 0);

  const langCounts = new Map<string, number>();
  for (const r of list) {
    if (r.language) {
      langCounts.set(r.language, (langCounts.get(r.language) ?? 0) + 1);
    }
  }
  const uniqueLanguages = langCounts.size;
  const topLanguage =
    [...langCounts.entries()].sort((a, b) => b[1] - a[1])[0]?.[0] ?? null;

  return (
    <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
      <div className="rounded-xl border border-border bg-card p-3.5 shadow-sm">
        <div className="flex items-center justify-between text-xs text-muted-foreground">
          <span>Connected Repos</span>
          <FolderGit2 className="size-3.5" />
        </div>
        <p className="mt-2 font-mono text-2xl font-semibold tabular-nums tracking-tight">
          {totalRepos}
        </p>
      </div>

      <div className="rounded-xl border border-border bg-card p-3.5 shadow-sm">
        <div className="flex items-center justify-between text-xs text-muted-foreground">
          <span>Indexed &amp; Ready</span>
          <span className="size-2 rounded-full bg-emerald-500" />
        </div>
        <p className="mt-2 font-mono text-2xl font-semibold tabular-nums tracking-tight">
          {readyRepos.length}
        </p>
      </div>

      <div className="rounded-xl border border-border bg-card p-3.5 shadow-sm">
        <div className="flex items-center justify-between text-xs text-muted-foreground">
          <span>Total Vector Chunks</span>
          <Database className="size-3.5 text-primary" />
        </div>
        <p className="mt-2 font-mono text-2xl font-semibold tabular-nums tracking-tight">
          {totalChunks.toLocaleString()}
        </p>
      </div>

      <div className="rounded-xl border border-border bg-card p-3.5 shadow-sm">
        <div className="flex items-center justify-between text-xs text-muted-foreground">
          <span>Languages</span>
          <Code2 className="size-3.5" />
        </div>
        <div className="mt-2 flex items-center justify-between gap-2">
          <p className="font-mono text-2xl font-semibold tabular-nums tracking-tight">
            {uniqueLanguages}
          </p>
          {topLanguage && (
            <Badge
              variant="secondary"
              className="gap-1 font-mono text-[11px] font-normal"
            >
              <Layers className="size-3 text-primary" />
              {topLanguage}
            </Badge>
          )}
        </div>
      </div>
    </div>
  );
}
