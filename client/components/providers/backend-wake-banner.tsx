"use client";

import { useQueryClient } from "@tanstack/react-query";
import { RefreshCw, ServerCrash, X } from "lucide-react";
import { useCallback, useEffect, useState, useSyncExternalStore } from "react";

import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Spinner } from "@/components/ui/spinner";
import { getApiBaseUrl } from "@/lib/api";
import {
  getWakeState,
  markBackendAwake,
  pingBackendHealth,
  resetWakeCountdown,
  subscribeWakeState,
  tickWakeCountdown,
} from "@/lib/backend-wake";

function formatCountdown(seconds: number) {
  const mins = Math.floor(seconds / 60);
  const secs = seconds % 60;
  return `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
}

export function BackendWakeBanner() {
  const queryClient = useQueryClient();
  const { isWaking, secondsLeft } = useSyncExternalStore(
    subscribeWakeState,
    getWakeState,
    getWakeState
  );
  const [checking, setChecking] = useState(false);

  const checkAndRecover = useCallback(async () => {
    setChecking(true);
    try {
      const ok = await pingBackendHealth(getApiBaseUrl());
      if (ok) {
        markBackendAwake();
        await queryClient.invalidateQueries();
      } else {
        resetWakeCountdown();
      }
    } finally {
      setChecking(false);
    }
  }, [queryClient]);

  // 1-second countdown timer while waking
  useEffect(() => {
    if (!isWaking) return;
    const timer = window.setInterval(() => {
      tickWakeCountdown();
    }, 1000);
    return () => window.clearInterval(timer);
  }, [isWaking]);

  // Silent background health poll every 4 seconds while waking
  useEffect(() => {
    if (!isWaking) return;
    const poll = window.setInterval(async () => {
      const ok = await pingBackendHealth(getApiBaseUrl());
      if (ok) {
        markBackendAwake();
        await queryClient.invalidateQueries();
      }
    }, 4000);
    return () => window.clearInterval(poll);
  }, [isWaking, queryClient]);

  if (!isWaking) {
    return null;
  }

  return (
    <div
      role="status"
      aria-live="polite"
      className="fixed inset-x-0 bottom-4 z-50 mx-auto w-full max-w-lg px-4"
    >
      <Alert className="border-amber-500/40 bg-card/95 shadow-xl backdrop-blur-md">
        <ServerCrash className="size-4 text-amber-500" />
        <div className="flex flex-col gap-2 pr-6">
          <div className="flex items-center justify-between gap-2">
            <AlertTitle className="text-sm font-semibold">
              Waking up backend…
            </AlertTitle>
            <span className="inline-flex items-center gap-1.5 rounded-md bg-muted px-2 py-0.5 font-mono text-xs font-medium tabular-nums text-foreground">
              <Spinner className="size-3" />
              {formatCountdown(secondsLeft)}
            </span>
          </div>
          <AlertDescription className="space-y-1.5 text-xs leading-relaxed">
            <p className="text-foreground/90">
              Backend is waking up from free-tier sleep (Render). Please try
              again in ~1 minute.
            </p>
            <p className="text-[11px] text-muted-foreground">
              Free-tier hosting note: idle containers spin down after 15 min;
              no code error occurred.
            </p>
          </AlertDescription>
          <div className="flex items-center gap-2 pt-1">
            <Button
              size="xs"
              variant="outline"
              onClick={() => void checkAndRecover()}
              disabled={checking}
              className="gap-1.5"
            >
              {checking ? (
                <Spinner className="size-3" />
              ) : (
                <RefreshCw className="size-3" />
              )}
              Retry Now
            </Button>
          </div>
        </div>
        <button
          type="button"
          onClick={markBackendAwake}
          aria-label="Dismiss wake-up notice"
          className="absolute top-2.5 right-2.5 rounded-md p-1 text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
        >
          <X className="size-3.5" />
        </button>
      </Alert>
    </div>
  );
}
