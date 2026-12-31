import Link from "next/link";
import {
  ArrowRight,
  FileCode2,
  FolderGit2,
  GitBranch,
  MessageSquareCode,
  Sparkles,
  Terminal,
} from "lucide-react";

import { GitHubIcon } from "@/components/icons/github-icon";
import { RepoLensIcon } from "@/components/icons/repolens-icon";
import { BrandMark } from "@/components/layout/app-shell";
import { Badge } from "@/components/ui/badge";
import { buttonVariants } from "@/components/ui/button";
import { ModeToggle } from "@/components/ui/mode-toggle";
import { getGithubLoginUrl } from "@/lib/api";
import { cn } from "@/lib/utils";

export default function HomePage() {
  return (
    <div className="relative min-h-svh overflow-hidden bg-background">
      <div
        className="pointer-events-none absolute inset-0"
        style={{
          backgroundImage:
            "radial-gradient(ellipse 80% 50% at 50% -10%, oklch(from var(--primary) l c h / 0.14), transparent 60%)",
        }}
      />

      <header className="relative z-10 mx-auto flex h-14 w-full max-w-5xl items-center justify-between border-b border-border/50 px-4">
        <BrandMark />
        <div className="flex items-center gap-2">
          <ModeToggle />
          <Link
            href="/login"
            className={cn(buttonVariants({ variant: "ghost", size: "sm" }))}
          >
            Sign in
          </Link>
        </div>
      </header>

      <main className="relative z-10 mx-auto flex w-full max-w-5xl flex-col gap-12 px-4 py-12 md:py-20">
        <section className="mx-auto max-w-2xl space-y-6 text-center">
          <div className="mx-auto flex flex-col items-center gap-4">
            <RepoLensIcon className="size-12 rounded-2xl shadow-md" />
            <Badge
              variant="outline"
              className="gap-1.5 border-border/80 bg-card/60 px-3 py-1 font-mono text-[11px] text-muted-foreground backdrop-blur"
            >
              <Sparkles className="size-3 text-primary" />
              Repository-aware RAG with grounded citations
            </Badge>
          </div>

          <div className="space-y-3">
            <h1 className="font-heading text-4xl font-semibold tracking-tight sm:text-5xl">
              Understand any codebase in seconds
            </h1>
            <p className="text-base text-muted-foreground text-balance sm:text-lg">
              Connect GitHub, embed source files into PostgreSQL{" "}
              <code className="rounded bg-muted px-1.5 py-0.5 font-mono text-xs text-foreground">
                pgvector
              </code>
              , and stream answers cited to exact file paths.
            </p>
          </div>

          <div className="flex flex-wrap items-center justify-center gap-3 pt-1">
            <a
              href={getGithubLoginUrl()}
              className={cn(
                buttonVariants({ size: "lg" }),
                "inline-flex items-center gap-2 shadow-sm"
              )}
            >
              <GitHubIcon className="size-4" />
              Continue with GitHub
              <ArrowRight className="size-4" />
            </a>
            <Link
              href="/login"
              className={cn(buttonVariants({ variant: "outline", size: "lg" }))}
            >
              Sign-in options
            </Link>
          </div>
        </section>

        {/* Architecture & Sample Query Workbench Preview */}
        <section className="overflow-hidden rounded-2xl border border-border/80 bg-card/80 shadow-xl backdrop-blur-xl">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border/70 bg-muted/30 px-4 py-2.5 text-xs">
            <div className="flex items-center gap-2 font-mono text-muted-foreground">
              <Terminal className="size-3.5 text-primary" />
              <span>repolens-workbench</span>
              <span className="text-border">/</span>
              <span className="text-foreground">sample-query</span>
            </div>
            <div className="flex items-center gap-2 font-mono text-[11px] text-muted-foreground">
              <span className="inline-flex items-center gap-1 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-2 py-0.5 text-emerald-500">
                <span className="size-1.5 rounded-full bg-emerald-500" />
                READY
              </span>
              <span className="hidden items-center gap-1 sm:inline-flex">
                <GitBranch className="size-3" />
                main
              </span>
            </div>
          </div>

          <div className="grid divide-y divide-border/70 md:grid-cols-5 md:divide-x md:divide-y-0">
            <div className="space-y-3 p-4 md:col-span-2">
              <p className="text-[11px] font-medium tracking-wider text-muted-foreground uppercase">
                Pipeline
              </p>
              <div className="space-y-2 text-xs">
                {[
                  {
                    step: "01",
                    title: "GitHub OAuth",
                    desc: "Read-only repo sync",
                  },
                  {
                    step: "02",
                    title: "CodeChunker → pgvector",
                    desc: "Metadata-tagged HNSW index",
                  },
                  {
                    step: "03",
                    title: "Spring AI SSE",
                    desc: "Streaming + citation mapping",
                  },
                ].map((item) => (
                  <div
                    key={item.step}
                    className="flex items-start gap-2.5 rounded-lg border border-border/60 bg-background/60 p-2.5"
                  >
                    <span className="font-mono text-[11px] text-primary">
                      {item.step}
                    </span>
                    <div className="min-w-0">
                      <p className="font-medium text-foreground">{item.title}</p>
                      <p className="text-muted-foreground">{item.desc}</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="flex flex-col justify-between gap-4 p-4 md:col-span-3">
              <div className="space-y-3">
                <div className="ml-auto max-w-[85%] rounded-2xl rounded-tr-sm bg-primary px-3.5 py-2 text-xs text-primary-foreground">
                  How are repository embeddings isolated per repo during
                  retrieval?
                </div>
                <div className="space-y-2 rounded-2xl rounded-tl-sm border border-border/70 bg-background/80 p-3.5 text-xs leading-relaxed text-foreground/90">
                  <p>
                    Every chunk is tagged with{" "}
                    <code className="rounded bg-muted px-1 py-0.5 font-mono text-[11px]">
                      repositoryId
                    </code>{" "}
                    during indexing in{" "}
                    <code className="rounded bg-muted px-1 py-0.5 font-mono text-[11px]">
                      CodeChunker
                    </code>
                    . At query time,{" "}
                    <code className="rounded bg-muted px-1 py-0.5 font-mono text-[11px]">
                      CodeContextRetriever
                    </code>{" "}
                    enforces a metadata filter before running similarity search.
                  </p>
                  <div className="flex flex-wrap gap-1.5 pt-1">
                    {[
                      "CodeChunker.java:42",
                      "CodeContextRetriever.java:24",
                    ].map((cite) => (
                      <span
                        key={cite}
                        className="inline-flex items-center gap-1 rounded-md border border-border/80 bg-muted/60 px-2 py-0.5 font-mono text-[11px] text-muted-foreground"
                      >
                        <FileCode2 className="size-3 text-primary" />
                        {cite}
                      </span>
                    ))}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>

        <section className="grid gap-4 md:grid-cols-3">
          {[
            {
              title: "Connect GitHub",
              body: "Sign in via OAuth2 with read-only repo access for public and private codebases.",
              icon: FolderGit2,
            },
            {
              title: "Index with RAG",
              body: "Filter, chunk, and embed source files into PostgreSQL + pgvector with HNSW search.",
              icon: Sparkles,
            },
            {
              title: "Ask Anything",
              body: "Stream grounded answers over SSE with clickable file-path citations.",
              icon: MessageSquareCode,
            },
          ].map((item) => (
            <div
              key={item.title}
              className="rounded-2xl border border-border bg-card p-5 shadow-sm transition-all hover:border-zinc-400 dark:hover:border-zinc-600"
            >
              <div className="mb-3 flex size-9 items-center justify-center rounded-xl border border-border bg-muted/60">
                <item.icon className="size-4 text-primary" />
              </div>
              <h2 className="text-sm font-medium">{item.title}</h2>
              <p className="mt-1 text-xs leading-relaxed text-muted-foreground">
                {item.body}
              </p>
            </div>
          ))}
        </section>
      </main>

      <footer className="relative z-10 border-t border-border/60 bg-card/40">
        <div className="mx-auto flex w-full max-w-5xl flex-col items-center justify-between gap-2 px-4 py-5 text-xs text-muted-foreground sm:flex-row">
          <div className="flex items-center gap-2 font-mono">
            <RepoLensIcon className="size-4 rounded" />
            <span>RepoLens</span>
          </div>
          <p className="font-mono text-[11px]">
            Spring Boot · PostgreSQL pgvector · Next.js · TanStack Query
          </p>
        </div>
      </footer>
    </div>
  );
}
