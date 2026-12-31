"use client";

import {
  Check,
  Cpu,
  Database,
  ExternalLink,
  FolderGit2,
  LogOut,
  Monitor,
  Moon,
  Server,
  Sun,
} from "lucide-react";
import { useTheme } from "next-themes";

import { GitHubIcon } from "@/components/icons/github-icon";
import { Avatar, AvatarFallback, AvatarImage } from "@/components/ui/avatar";
import { Badge } from "@/components/ui/badge";
import { Button, buttonVariants } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Separator } from "@/components/ui/separator";
import { useCurrentUser, useLogout } from "@/hooks/use-auth";
import { useRepos } from "@/hooks/use-repos";
import { cn } from "@/lib/utils";

const THEME_OPTIONS = [
  {
    id: "light" as const,
    label: "Light",
    icon: Sun,
    canvasClass: "bg-zinc-100 border-zinc-300",
    sidebarClass: "bg-zinc-50 border-r border-zinc-200",
    cardClass: "bg-white border border-zinc-200",
    lineClass: "bg-zinc-300",
    accentClass: "bg-emerald-600",
  },
  {
    id: "dark" as const,
    label: "Dark",
    icon: Moon,
    canvasClass: "bg-zinc-950 border-zinc-800",
    sidebarClass: "bg-zinc-900 border-r border-zinc-800",
    cardClass: "bg-zinc-900 border border-zinc-800",
    lineClass: "bg-zinc-700",
    accentClass: "bg-emerald-500",
  },
  {
    id: "system" as const,
    label: "System",
    icon: Monitor,
    canvasClass:
      "bg-gradient-to-br from-zinc-100 via-zinc-100 to-zinc-950 border-zinc-400 dark:border-zinc-700",
    sidebarClass: "bg-zinc-50/90 border-r border-zinc-300",
    cardClass: "bg-white/90 border border-zinc-300",
    lineClass: "bg-zinc-400",
    accentClass: "bg-emerald-500",
  },
];

export function SettingsDashboard() {
  const { data: user } = useCurrentUser();
  const reposQuery = useRepos();
  const logout = useLogout();
  const { theme, setTheme } = useTheme();

  const repos = reposQuery.data ?? [];
  const readyRepos = repos.filter((r) => r.indexStatus === "READY");
  const totalChunks = readyRepos.reduce((sum, r) => sum + (r.chunkCount || 0), 0);

  return (
    <div className="mx-auto w-full max-w-5xl flex-1 p-4 md:p-6">
      <div className="grid gap-6 lg:grid-cols-2">
        {/* Left column: Profile + Account Actions */}
        <div className="flex flex-col gap-6">
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Profile</CardTitle>
              <CardDescription>
                Your GitHub account connected to RepoLens.
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="flex items-center gap-4">
                <Avatar className="size-14 rounded-xl border border-border">
                  <AvatarImage
                    src={user?.avatarUrl ?? undefined}
                    alt={user?.displayName}
                  />
                  <AvatarFallback className="rounded-xl">
                    {(user?.displayName ?? "RL").slice(0, 2).toUpperCase()}
                  </AvatarFallback>
                </Avatar>
                <div className="min-w-0">
                  <p className="truncate font-medium">{user?.displayName}</p>
                  <p className="truncate font-mono text-xs text-muted-foreground">
                    @{user?.githubUsername}
                  </p>
                </div>
              </div>

              <Separator />

              <div className="grid gap-3 text-sm">
                <div className="flex items-center justify-between gap-3">
                  <span className="text-muted-foreground">Display name</span>
                  <span className="font-medium">{user?.displayName ?? "—"}</span>
                </div>
                <div className="flex items-center justify-between gap-3">
                  <span className="text-muted-foreground">GitHub handle</span>
                  <span className="font-mono text-xs font-medium">
                    @{user?.githubUsername ?? "—"}
                  </span>
                </div>
                <div className="flex items-center justify-between gap-3">
                  <span className="text-muted-foreground">Authentication</span>
                  <Badge variant="secondary" className="gap-1.5 font-normal">
                    <GitHubIcon className="size-3.5" />
                    GitHub OAuth
                  </Badge>
                </div>
              </div>
            </CardContent>
          </Card>

          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Account actions</CardTitle>
              <CardDescription>
                Manage your GitHub OAuth access and active session.
              </CardDescription>
            </CardHeader>
            <CardContent className="flex flex-col gap-3 sm:flex-row">
              <a
                href="https://github.com/settings/applications"
                target="_blank"
                rel="noreferrer"
                className={cn(
                  buttonVariants({ variant: "outline" }),
                  "justify-start gap-2"
                )}
              >
                <GitHubIcon className="size-4" />
                Manage on GitHub
                <ExternalLink className="size-3.5 opacity-60" />
              </a>
              <Button
                variant="destructive"
                className="justify-start gap-2"
                onClick={() => logout.mutate()}
                disabled={logout.isPending}
              >
                <LogOut className="size-4" />
                {logout.isPending ? "Logging out…" : "Log out"}
              </Button>
            </CardContent>
          </Card>
        </div>

        {/* Right column: Visual Theme Picker + Workspace Summary + Stack Info */}
        <div className="flex flex-col gap-6">
          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Appearance</CardTitle>
              <CardDescription>
                Choose how RepoLens looks across your workspace.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-3 gap-3">
                {THEME_OPTIONS.map((option) => {
                  const active = (theme ?? "dark") === option.id;
                  return (
                    <button
                      key={option.id}
                      type="button"
                      onClick={() => setTheme(option.id)}
                      aria-pressed={active}
                      className={cn(
                        "group flex flex-col gap-2 rounded-xl border p-2 text-left transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring",
                        active
                          ? "border-primary bg-primary/5 ring-1 ring-primary/40"
                          : "border-border bg-background hover:border-zinc-400 dark:hover:border-zinc-600"
                      )}
                    >
                      {/* Mini UI preview thumbnail */}
                      <div
                        className={cn(
                          "flex h-16 w-full overflow-hidden rounded-lg border",
                          option.canvasClass
                        )}
                      >
                        <div className={cn("w-5 shrink-0 p-1", option.sidebarClass)}>
                          <div className={cn("h-1.5 w-full rounded-sm", option.accentClass)} />
                          <div className={cn("mt-1.5 h-1 w-3 rounded-sm opacity-60", option.lineClass)} />
                          <div className={cn("mt-1 h-1 w-2.5 rounded-sm opacity-40", option.lineClass)} />
                        </div>
                        <div className="flex flex-1 flex-col gap-1.5 p-1.5">
                          <div className={cn("h-4 w-full rounded-sm p-1", option.cardClass)}>
                            <div className={cn("h-1 w-8 rounded-sm", option.lineClass)} />
                          </div>
                          <div className="grid flex-1 grid-cols-2 gap-1">
                            <div className={cn("rounded-sm", option.cardClass)} />
                            <div className={cn("rounded-sm", option.cardClass)} />
                          </div>
                        </div>
                      </div>

                      <div className="flex items-center justify-between px-0.5 text-xs font-medium">
                        <span className="inline-flex items-center gap-1.5">
                          <option.icon className="size-3.5 text-muted-foreground" />
                          {option.label}
                        </span>
                        {active && <Check className="size-3.5 text-primary" />}
                      </div>
                    </button>
                  );
                })}
              </div>
            </CardContent>
          </Card>

          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>Workspace Index Summary</CardTitle>
              <CardDescription>
                Live vector index metrics from your connected repositories.
              </CardDescription>
            </CardHeader>
            <CardContent>
              <div className="grid grid-cols-3 gap-3">
                <div className="rounded-lg border border-border bg-background/60 p-3">
                  <p className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
                    <FolderGit2 className="size-3" />
                    Total
                  </p>
                  <p className="mt-1 font-mono text-lg font-semibold tabular-nums">
                    {reposQuery.isLoading ? "—" : repos.length}
                  </p>
                </div>
                <div className="rounded-lg border border-border bg-background/60 p-3">
                  <p className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
                    <span className="size-1.5 rounded-full bg-emerald-500" />
                    Ready
                  </p>
                  <p className="mt-1 font-mono text-lg font-semibold tabular-nums">
                    {reposQuery.isLoading ? "—" : readyRepos.length}
                  </p>
                </div>
                <div className="rounded-lg border border-border bg-background/60 p-3">
                  <p className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
                    <Database className="size-3 text-primary" />
                    Chunks
                  </p>
                  <p className="mt-1 font-mono text-lg font-semibold tabular-nums">
                    {reposQuery.isLoading ? "—" : totalChunks.toLocaleString()}
                  </p>
                </div>
              </div>
            </CardContent>
          </Card>

          <Card className="shadow-sm">
            <CardHeader>
              <CardTitle>System Stack</CardTitle>
              <CardDescription>
                Runtime architecture powering RepoLens RAG.
              </CardDescription>
            </CardHeader>
            <CardContent className="grid gap-2.5 text-xs">
              <div className="flex items-center justify-between rounded-lg border border-border bg-background/60 px-3 py-2">
                <span className="inline-flex items-center gap-2 text-muted-foreground">
                  <Server className="size-3.5 text-primary" />
                  Backend &amp; Orchestration
                </span>
                <span className="font-mono font-medium">
                  Spring Boot + Spring AI
                </span>
              </div>
              <div className="flex items-center justify-between rounded-lg border border-border bg-background/60 px-3 py-2">
                <span className="inline-flex items-center gap-2 text-muted-foreground">
                  <Database className="size-3.5 text-primary" />
                  Vector Store
                </span>
                <span className="font-mono font-medium">
                  PostgreSQL pgvector
                </span>
              </div>
              <div className="flex items-center justify-between rounded-lg border border-border bg-background/60 px-3 py-2">
                <span className="inline-flex items-center gap-2 text-muted-foreground">
                  <Cpu className="size-3.5 text-primary" />
                  Inference &amp; Embeddings
                </span>
                <span className="font-mono font-medium">Groq + Gemini</span>
              </div>
            </CardContent>
          </Card>
        </div>
      </div>
    </div>
  );
}
