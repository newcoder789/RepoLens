"use client";

import { useMemo, useState } from "react";
import { FolderGit2 } from "lucide-react";

import {
  DashboardHeader,
  type RepoSort,
} from "@/components/dashboard/dashboard-header";
import { ReadyQuickLaunch } from "@/components/dashboard/ready-quick-launch";
import { RepoCard } from "@/components/dashboard/repo-card";
import { WorkspaceSummaryStrip } from "@/components/dashboard/workspace-summary-strip";
import { Button } from "@/components/ui/button";
import {
  Empty,
  EmptyDescription,
  EmptyHeader,
  EmptyMedia,
  EmptyTitle,
} from "@/components/ui/empty";
import { Skeleton } from "@/components/ui/skeleton";
import { useRefreshRepos, useRepos } from "@/hooks/use-repos";
import type { IndexStatus } from "@/lib/api";

type FilterStatus = "ALL" | IndexStatus;

const STATUS_RANK: Record<IndexStatus, number> = {
  READY: 0,
  INDEXING: 1,
  FAILED: 2,
  PENDING: 3,
};

export function RepoDashboard() {
  const reposQuery = useRepos();
  const refresh = useRefreshRepos();
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState<FilterStatus>("ALL");
  const [visibility, setVisibility] = useState<"all" | "public" | "private">(
    "all"
  );
  const [sort, setSort] = useState<RepoSort>("default");

  const filtered = useMemo(() => {
    const list = reposQuery.data ?? [];
    const q = search.trim().toLowerCase();

    const matching = list.filter((repo) => {
      if (status !== "ALL" && repo.indexStatus !== status) return false;
      if (visibility === "private" && !repo.isPrivate) return false;
      if (visibility === "public" && repo.isPrivate) return false;
      if (!q) return true;
      return (
        repo.fullName.toLowerCase().includes(q) ||
        (repo.description ?? "").toLowerCase().includes(q) ||
        (repo.language ?? "").toLowerCase().includes(q)
      );
    });

    if (sort === "default") return matching;

    return [...matching].sort((a, b) => {
      if (sort === "ready") {
        const diff = STATUS_RANK[a.indexStatus] - STATUS_RANK[b.indexStatus];
        return diff !== 0 ? diff : a.fullName.localeCompare(b.fullName);
      }
      if (sort === "recent") {
        const timeA = a.indexedAt ? new Date(a.indexedAt).getTime() : 0;
        const timeB = b.indexedAt ? new Date(b.indexedAt).getTime() : 0;
        return timeB - timeA || a.fullName.localeCompare(b.fullName);
      }
      return a.fullName.localeCompare(b.fullName);
    });
  }, [reposQuery.data, search, status, visibility, sort]);

  const readyCount =
    reposQuery.data?.filter((r) => r.indexStatus === "READY").length ?? 0;

  return (
    <div className="flex min-h-full flex-col">
      <DashboardHeader
        search={search}
        onSearchChange={setSearch}
        visibility={visibility}
        onVisibilityChange={setVisibility}
        status={status}
        onStatusChange={setStatus}
        sort={sort}
        onSortChange={setSort}
        totalCount={reposQuery.data?.length}
        readyCount={readyCount}
        onSync={() => refresh.mutate()}
        isSyncing={refresh.isPending || reposQuery.isFetching}
      />

      <div className="flex flex-1 flex-col gap-5 p-4 md:p-6">
        <WorkspaceSummaryStrip
          repos={reposQuery.data}
          isLoading={reposQuery.isLoading}
        />

        {reposQuery.isSuccess && (
          <ReadyQuickLaunch repos={reposQuery.data} />
        )}

        {reposQuery.isLoading && (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {Array.from({ length: 6 }).map((_, i) => (
              <Skeleton key={i} className="h-64 rounded-2xl" />
            ))}
          </div>
        )}

        {reposQuery.isError && (
          <Empty className="border border-dashed">
            <EmptyHeader>
              <EmptyMedia variant="icon">
                <FolderGit2 />
              </EmptyMedia>
              <EmptyTitle>Couldn’t load repositories</EmptyTitle>
              <EmptyDescription>
                {(reposQuery.error as Error).message}
              </EmptyDescription>
            </EmptyHeader>
            <Button onClick={() => void reposQuery.refetch()}>Try again</Button>
          </Empty>
        )}

        {reposQuery.isSuccess && filtered.length === 0 && (
          <Empty className="border border-dashed">
            <EmptyHeader>
              <EmptyMedia variant="icon">
                <FolderGit2 />
              </EmptyMedia>
              <EmptyTitle>No repositories match</EmptyTitle>
              <EmptyDescription>
                Try clearing filters or syncing again.
              </EmptyDescription>
            </EmptyHeader>
          </Empty>
        )}

        {reposQuery.isSuccess && filtered.length > 0 && (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {filtered.map((repo) => (
              <RepoCard key={repo.id} repo={repo} />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
