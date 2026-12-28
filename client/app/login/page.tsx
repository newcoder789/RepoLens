"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState } from "react";
import { AlertCircle, ChevronDown, ShieldCheck } from "lucide-react";
import { GitHubIcon } from "@/components/icons/github-icon";
import { BrandMark } from "@/components/layout/app-shell";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { buttonVariants } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import {
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from "@/components/ui/collapsible";
import { ModeToggle } from "@/components/ui/mode-toggle";
import { Spinner } from "@/components/ui/spinner";
import { useCurrentUser } from "@/hooks/use-auth";
import { getGithubLoginUrl } from "@/lib/api";
import { cn } from "@/lib/utils";

const OAUTH_ERROR_MESSAGES: Record<
  string,
  { title: string; description: string }
> = {
  oauth_failed: {
    title: "GitHub sign-in failed",
    description:
      "We couldn't complete authentication with GitHub. Please try again or check that your GitHub account allows OAuth apps.",
  },
  access_denied: {
    title: "Authorization cancelled",
    description:
      "You declined the GitHub permission request. Grant read access when prompted to sign in and index repositories.",
  },
};

function getOAuthErrorCopy(errorCode: string) {
  return (
    OAUTH_ERROR_MESSAGES[errorCode] ?? {
      title: "Unable to sign in",
      description:
        "Something went wrong during GitHub OAuth sign-in. Please try again.",
    }
  );
}

function LoginLoading() {
  return (
    <div className="flex min-h-svh items-center justify-center bg-background">
      <Spinner className="size-8" />
    </div>
  );
}

function LoginContent() {
  const params = useSearchParams();
  const router = useRouter();
  const error = params.get("error");
  const next = params.get("next") || "/dashboard";

  const [isRedirecting, setIsRedirecting] = useState(false);
  const [permissionsOpen, setPermissionsOpen] = useState(false);

  const { data: user, isLoading } = useCurrentUser();

  useEffect(() => {
    if (!isLoading && user) {
      router.replace(next);
    }
  }, [isLoading, user, next, router]);

  if (isLoading || user) {
    return <LoginLoading />;
  }

  const errorCopy = error ? getOAuthErrorCopy(error) : null;

  return (
    <div
      className="relative flex min-h-svh flex-col overflow-hidden bg-background"
      style={{
        backgroundImage:
          "radial-gradient(ellipse 80% 50% at 50% -10%, oklch(from var(--primary) l c h / 0.1), transparent 55%)",
      }}
    >
      <header className="flex h-14 shrink-0 items-center justify-between px-4">
        <Link
          href="/"
          className="rounded-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
        >
          <BrandMark />
        </Link>
        <ModeToggle />
      </header>

      <main className="flex flex-1 items-center justify-center px-4 py-8">
        <Card className="w-full max-w-sm border-border/70 bg-card/90 shadow-lg backdrop-blur-xl">
          <CardHeader className="items-center text-center">
            <div className="mb-2 flex size-12 items-center justify-center rounded-2xl bg-foreground text-background shadow-sm">
              <GitHubIcon className="size-6" />
            </div>
            <CardTitle className="text-xl font-semibold tracking-tight">
              Sign in to RepoLens
            </CardTitle>
            <CardDescription>
              Connect GitHub to index and chat with your repositories.
            </CardDescription>
          </CardHeader>

          <CardContent className="flex flex-col gap-4">
            {errorCopy && (
              <Alert variant="destructive" aria-live="polite">
                <AlertCircle className="size-4" />
                <AlertTitle>{errorCopy.title}</AlertTitle>
                <AlertDescription>{errorCopy.description}</AlertDescription>
              </Alert>
            )}

            <a
              href={getGithubLoginUrl()}
              onClick={() => setIsRedirecting(true)}
              aria-busy={isRedirecting}
              className={cn(
                buttonVariants({ size: "lg" }),
                "w-full gap-2",
                isRedirecting && "pointer-events-none opacity-80"
              )}
            >
              {isRedirecting ? (
                <>
                  <Spinner className="size-4" />
                  <span>Redirecting to GitHub…</span>
                </>
              ) : (
                <>
                  <GitHubIcon className="size-4" />
                  <span>Continue with GitHub</span>
                </>
              )}
            </a>

            <Collapsible
              open={permissionsOpen}
              onOpenChange={setPermissionsOpen}
              className="rounded-lg border border-border/60 bg-muted/30 px-3 py-2 text-xs text-muted-foreground"
            >
              <CollapsibleTrigger className="flex w-full items-center justify-between gap-2 text-left font-medium text-foreground/90 transition-colors hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring rounded-sm">
                <span className="flex items-center gap-1.5">
                  <ShieldCheck className="size-3.5 text-primary" />
                  What permissions we request
                </span>
                <ChevronDown
                  className={cn(
                    "size-3.5 shrink-0 transition-transform duration-200",
                    permissionsOpen && "rotate-180"
                  )}
                />
              </CollapsibleTrigger>
              <CollapsibleContent className="pt-2 leading-relaxed">
                Read-only access to your profile and selected repos so we can index and
                search your code. We never modify files or push commits.
              </CollapsibleContent>
            </Collapsible>
          </CardContent>
        </Card>
      </main>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={<LoginLoading />}>
      <LoginContent />
    </Suspense>
  );
}