"use client";

import Link from "next/link";
import { ArrowRight, MessageSquareCode } from "lucide-react";

import { LanguageIcon } from "@/components/icons/language-icon";
import { buttonVariants } from "@/components/ui/button";
import type { Repository } from "@/lib/api";
import { cn } from "@/lib/utils";

export function ReadyQuickLaunch({ repos }: { repos: Repository[] }) {
  const ready = repos.filter((r) => r.indexStatus === "READY");
  if (ready.length === 0) return null;

  return (
    <section className="space-y-2.5 rounded-xl border border-border bg-card/70 p-3.5 shadow-sm">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-xs font-medium text-foreground">
          <span className="size-2 rounded-full bg-emerald-500" />
          <MessageSquareCode className="size-3.5 text-primary" />
          <span>Ready to Chat</span>
          <span className="font-mono text-[11px] text-muted-foreground">
            ({ready.length})
          </span>
        </div>
        <span className="hidden text-[11px] text-muted-foreground sm:inline">
          Jump straight into an indexed repository
        </span>
      </div>

      <div className="flex gap-2.5 overflow-x-auto pb-1">
        {ready.map((repo) => (
          <div
            key={repo.id}
            className="flex min-w-[240px] shrink-0 items-center justify-between gap-3 rounded-lg border border-border bg-background/80 px-3 py-2 shadow-xs transition-colors hover:border-zinc-400 dark:hover:border-zinc-600"
          >
            <div className="flex min-w-0 items-center gap-2.5">
              <LanguageIcon language={repo.language} size="sm" />
              <div className="min-w-0">
                <p className="truncate text-xs font-medium text-foreground">
                  {repo.name}
                </p>
                <p className="truncate font-mono text-[11px] text-muted-foreground">
                  {repo.chunkCount.toLocaleString()} chunks
                </p>
              </div>
            </div>
            <Link
              href={`/chat/${repo.id}`}
              className={cn(
                buttonVariants({ size: "xs", variant: "secondary" }),
                "shrink-0 gap-1"
              )}
            >
              Open Chat
              <ArrowRight className="size-3" />
            </Link>
          </div>
        ))}
      </div>
    </section>
  );
}
