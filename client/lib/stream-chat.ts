import { getApiBaseUrl, ApiError, type ChatMessage } from "@/lib/api";
import {
  isColdStartError,
  markBackendAwake,
  triggerBackendWakeUp,
} from "@/lib/backend-wake";

const CONNECT_TIMEOUT_MS = 15_000;
const WAKE_UP_MESSAGE =
  "Backend is waking up from free-tier sleep (Render). Please wait ~1 minute and resend.";

export type StreamChatHandlers = {
  onUserMessage?: (message: ChatMessage) => void;
  onToken?: (token: string) => void;
  onAssistantMessage?: (message: ChatMessage) => void;
  onDone?: () => void;
  onError?: (error: Error) => void;
  signal?: AbortSignal;
};

export async function streamChatMessage(
  sessionId: string,
  content: string,
  handlers: StreamChatHandlers = {}
): Promise<void> {
  const controller = new AbortController();
  const timeoutId = globalThis.setTimeout(
    () => controller.abort(new DOMException("Request timed out", "TimeoutError")),
    CONNECT_TIMEOUT_MS
  );
  const externalSignal = handlers.signal;
  const onExternalAbort = () => controller.abort(externalSignal?.reason);
  externalSignal?.addEventListener("abort", onExternalAbort, { once: true });

  let res: Response;
  try {
    res = await fetch(
      `${getApiBaseUrl()}/api/chat/sessions/${sessionId}/messages`,
      {
        method: "POST",
        credentials: "include",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ content }),
        signal: controller.signal,
      }
    );
  } catch (err) {
    if (isColdStartError(err, externalSignal?.aborted)) {
      triggerBackendWakeUp();
      throw new ApiError(503, WAKE_UP_MESSAGE);
    }
    throw err;
  } finally {
    globalThis.clearTimeout(timeoutId);
    externalSignal?.removeEventListener("abort", onExternalAbort);
  }

  if (!res.ok) {
    let message = res.statusText;
    try {
      const data = await res.json();
      message = data.message ?? data.error ?? message;
    } catch {
      // ignore
    }
    const err = new ApiError(res.status, message);
    if (isColdStartError(err)) {
      triggerBackendWakeUp();
      throw new ApiError(res.status, WAKE_UP_MESSAGE);
    }
    throw err;
  }

  markBackendAwake();

  if (!res.body) {
    throw new Error("No response body for SSE stream");
  }

  const reader = res.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;

    buffer += decoder.decode(value, { stream: true });
    const parts = buffer.split("\n\n");
    buffer = parts.pop() ?? "";

    for (const part of parts) {
      if (!part.trim()) continue;

      const lines = part.split("\n");
      let event = "message";
      const dataLines: string[] = [];

      for (const line of lines) {
        if (line.startsWith("event:")) {
          event = line.slice(6).trim();
        } else if (line.startsWith("data:")) {
          dataLines.push(line.slice(5).trimStart());
        }
      }

      const data = dataLines.join("\n");
      if (!data) continue;

      try {
        if (event === "token") {
          handlers.onToken?.(JSON.parse(data) as string);
        } else if (event === "user_message") {
          handlers.onUserMessage?.(JSON.parse(data) as ChatMessage);
        } else if (event === "assistant_message") {
          handlers.onAssistantMessage?.(JSON.parse(data) as ChatMessage);
        } else if (event === "error") {
          let errMsg = "Failed to generate response";
          try {
            const parsed = JSON.parse(data) as { message?: string };
            if (parsed?.message) errMsg = parsed.message;
          } catch {
            errMsg = data;
          }
          throw new Error(errMsg);
        } else if (event === "done") {
          handlers.onDone?.();
        }
      } catch (err) {
        if (event === "error") {
          throw err instanceof Error ? err : new Error("Stream error");
        }
        handlers.onError?.(
          err instanceof Error ? err : new Error("Failed to parse SSE event")
        );
      }
    }
  }

  handlers.onDone?.();
}
