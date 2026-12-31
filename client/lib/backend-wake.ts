const WAKE_COUNTDOWN_SECONDS = 60;

type WakeState = {
  isWaking: boolean;
  secondsLeft: number;
};

let state: WakeState = {
  isWaking: false,
  secondsLeft: WAKE_COUNTDOWN_SECONDS,
};

const listeners = new Set<() => void>();

function emit() {
  for (const listener of listeners) {
    listener();
  }
}

export function subscribeWakeState(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function getWakeState(): WakeState {
  return state;
}

export function triggerBackendWakeUp() {
  if (state.isWaking) return;
  state = {
    isWaking: true,
    secondsLeft: WAKE_COUNTDOWN_SECONDS,
  };
  emit();
}

export function tickWakeCountdown() {
  if (!state.isWaking) return;
  state = {
    ...state,
    secondsLeft: Math.max(0, state.secondsLeft - 1),
  };
  emit();
}

export function resetWakeCountdown() {
  if (!state.isWaking) return;
  state = {
    ...state,
    secondsLeft: WAKE_COUNTDOWN_SECONDS,
  };
  emit();
}

export function markBackendAwake() {
  if (!state.isWaking) return;
  state = {
    isWaking: false,
    secondsLeft: WAKE_COUNTDOWN_SECONDS,
  };
  emit();
}

export function isColdStartError(error: unknown, userAborted = false): boolean {
  if (userAborted) return false;

  if (typeof error === "object" && error !== null && "status" in error) {
    const status = (error as { status?: unknown }).status;
    if (status === 502 || status === 503 || status === 504) {
      return true;
    }
  }

  if (error instanceof TypeError) {
    // Fetch network / CORS-during-502 failures surface as TypeError ("Failed to fetch")
    return true;
  }

  if (error instanceof Error) {
    if (error.name === "TimeoutError" || error.name === "AbortError") {
      return true;
    }
    const msg = error.message.toLowerCase();
    if (
      msg.includes("failed to fetch") ||
      msg.includes("networkerror") ||
      msg.includes("load failed")
    ) {
      return true;
    }
  }

  return false;
}

export async function pingBackendHealth(baseUrl: string): Promise<boolean> {
  try {
    const res = await fetch(`${baseUrl}/api/health`, {
      method: "GET",
      cache: "no-store",
      signal: AbortSignal.timeout(8000),
    });
    return res.ok;
  } catch {
    return false;
  }
}
