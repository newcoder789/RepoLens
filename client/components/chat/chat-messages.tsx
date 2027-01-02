"use client";

import {
  AlertCircle,
  Bot,
  Check,
  Compass,
  Copy,
  GitBranch,
  Lightbulb,
  RotateCcw,
  Terminal,
  UserRound,
  Workflow,
  X,
} from "lucide-react";
import { useEffect, useRef, useState } from "react";

import { ChatMarkdown } from "@/components/chat/chat-markdown";
import { CitationChips } from "@/components/chat/citation-chips";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { Bubble, BubbleContent } from "@/components/ui/bubble";
import { Button } from "@/components/ui/button";
import {
  Message,
  MessageAvatar,
  MessageContent,
  MessageFooter,
  MessageGroup,
} from "@/components/ui/message";
import { ScrollArea } from "@/components/ui/scroll-area";
import { Skeleton } from "@/components/ui/skeleton";
import type { ChatMessage, Repository } from "@/lib/api";
import { cn } from "@/lib/utils";

const STARTER_PROMPTS = [
  {
    title: "Architecture Overview",
    description: "Summarize modules, layers, and key responsibilities",
    prompt: "Give me an architecture overview of this repository and its main modules.",
    icon: Compass,
  },
  {
    title: "Core Entry Points",
    description: "Locate startup files, controllers, or route handlers",
    prompt: "What are the core entry points and primary request handlers in this codebase?",
    icon: Terminal,
  },
  {
    title: "Explain Main Logic",
    description: "Trace the primary data flow end-to-end",
    prompt: "Walk through the main business logic and data flow end-to-end.",
    icon: Workflow,
  },
  {
    title: "Potential Improvements",
    description: "Spot edge cases, bottlenecks, or missing guards",
    prompt: "What potential edge cases, error handling gaps, or improvements stand out in this repo?",
    icon: Lightbulb,
  },
];

function CopyMarkdownButton({ content }: { content: string }) {
  const [copied, setCopied] = useState(false);

  function handleCopy() {
    void navigator.clipboard.writeText(content);
    setCopied(true);
    window.setTimeout(() => setCopied(false), 1600);
  }

  return (
    <button
      type="button"
      onClick={handleCopy}
      aria-label="Copy response markdown"
      className="inline-flex items-center gap-1 rounded-md px-1.5 py-0.5 text-[11px] font-medium text-muted-foreground transition-colors hover:bg-muted hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
    >
      {copied ? (
        <>
          <Check className="size-3 text-emerald-500" />
          <span>Copied</span>
        </>
      ) : (
        <>
          <Copy className="size-3" />
          <span>Copy</span>
        </>
      )}
    </button>
  );
}

export function ChatMessages({
  repo,
  messages,
  streamText,
  streamError,
  isLoading,
  onSelectPrompt,
  onRetry,
  onDismissError,
}: {
  repo: Repository;
  messages: ChatMessage[];
  streamText?: string;
  streamError?: string | null;
  isLoading?: boolean;
  onSelectPrompt?: (prompt: string) => void;
  onRetry?: () => void;
  onDismissError?: () => void;
}) {
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, streamText]);

  if (isLoading) {
    return (
      <div className="flex flex-1 flex-col gap-4 p-6">
        <Skeleton className="h-16 w-2/3 rounded-3xl" />
        <Skeleton className="ml-auto h-12 w-1/2 rounded-3xl" />
        <Skeleton className="h-24 w-3/4 rounded-3xl" />
      </div>
    );
  }

  return (
    <ScrollArea className="min-h-0 flex-1">
      <div className="mx-auto flex w-full max-w-3xl flex-col gap-5 px-4 py-6">
        {messages.length === 0 && !streamText && (
          <div className="space-y-5 rounded-2xl border border-border bg-card p-5 shadow-sm sm:p-6">
            <div className="space-y-1 text-center">
              <div className="mx-auto mb-2 inline-flex items-center gap-1.5 rounded-full border border-border bg-muted/50 px-2.5 py-0.5 font-mono text-[11px] text-muted-foreground">
                <GitBranch className="size-3 text-primary" />
                <span>{repo.fullName}</span>
              </div>
              <h2 className="font-heading text-lg font-semibold tracking-tight">
                Ask anything about this repository
              </h2>
              <p className="text-xs text-muted-foreground">
                Answers are retrieved from indexed vector chunks and cited to
                exact file paths.
              </p>
            </div>

            {onSelectPrompt && (
              <div className="grid gap-2.5 sm:grid-cols-2">
                {STARTER_PROMPTS.map((item) => (
                  <button
                    key={item.title}
                    type="button"
                    onClick={() => onSelectPrompt(item.prompt)}
                    className="group flex items-start gap-3 rounded-xl border border-border bg-background/70 p-3.5 text-left transition-all hover:border-zinc-400 hover:bg-muted/50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring dark:hover:border-zinc-600"
                  >
                    <div className="mt-0.5 flex size-7 shrink-0 items-center justify-center rounded-lg border border-border bg-card text-primary">
                      <item.icon className="size-3.5" />
                    </div>
                    <div className="min-w-0">
                      <p className="text-xs font-medium text-foreground">
                        {item.title}
                      </p>
                      <p className="mt-0.5 line-clamp-2 text-[11px] text-muted-foreground">
                        {item.description}
                      </p>
                    </div>
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        <MessageGroup>
          {messages.map((message) => {
            const isUser = message.role === "USER";
            return (
              <Message key={message.id} align={isUser ? "end" : "start"}>
                <MessageAvatar>
                  <Avatar className="size-8">
                    <AvatarFallback
                      className={cn(
                        isUser
                          ? "bg-zinc-900 text-zinc-100 dark:bg-zinc-800 dark:text-zinc-100"
                          : "border border-border bg-card text-primary"
                      )}
                    >
                      {isUser ? (
                        <UserRound className="size-4" />
                      ) : (
                        <Bot className="size-4" />
                      )}
                    </AvatarFallback>
                  </Avatar>
                </MessageAvatar>
                <MessageContent>
                  <Bubble
                    variant={isUser ? "default" : "outline"}
                    align={isUser ? "end" : "start"}
                    className={cn(
                      isUser
                        ? "[&_[data-slot=bubble-content]]:border-zinc-800 [&_[data-slot=bubble-content]]:bg-zinc-900 [&_[data-slot=bubble-content]]:text-white dark:[&_[data-slot=bubble-content]]:border-zinc-700/70 dark:[&_[data-slot=bubble-content]]:bg-zinc-800/90 dark:[&_[data-slot=bubble-content]]:text-zinc-100"
                        : "max-w-full [&_[data-slot=bubble-content]]:border-border [&_[data-slot=bubble-content]]:bg-card [&_[data-slot=bubble-content]]:shadow-xs"
                    )}
                  >
                    <BubbleContent
                      className={cn(!isUser && "w-full max-w-full px-4 py-3")}
                    >
                      {isUser ? (
                        <span className="whitespace-pre-wrap">
                          {message.content}
                        </span>
                      ) : (
                        <div className="space-y-2.5">
                          <div className="flex items-center justify-between gap-3 border-b border-border/60 pb-2">
                            <span className="inline-flex items-center gap-1.5 font-mono text-[11px] text-muted-foreground">
                              <span className="size-1.5 rounded-full bg-emerald-500" />
                              RepoLens · grounded
                            </span>
                            <CopyMarkdownButton content={message.content} />
                          </div>
                          <ChatMarkdown content={message.content} />
                        </div>
                      )}
                    </BubbleContent>
                  </Bubble>
                  {!isUser && message.citations?.length > 0 && (
                    <MessageFooter>
                      <CitationChips repo={repo} citations={message.citations} />
                    </MessageFooter>
                  )}
                </MessageContent>
              </Message>
            );
          })}

          {streamText && (
            <Message align="start">
              <MessageAvatar>
                <Avatar className="size-8">
                  <AvatarFallback className="border border-border bg-card text-primary">
                    <Bot className="size-4" />
                  </AvatarFallback>
                </Avatar>
              </MessageAvatar>
              <MessageContent>
                <Bubble
                  variant="outline"
                  align="start"
                  className="max-w-full [&_[data-slot=bubble-content]]:border-border [&_[data-slot=bubble-content]]:bg-card [&_[data-slot=bubble-content]]:shadow-xs"
                >
                  <BubbleContent className="w-full max-w-full px-4 py-3">
                    <div className="space-y-2.5">
                      <div className="flex items-center justify-between gap-3 border-b border-border/60 pb-2">
                        <span className="inline-flex items-center gap-1.5 font-mono text-[11px] text-muted-foreground">
                          <span className="size-1.5 animate-pulse rounded-full bg-emerald-500" />
                          RepoLens · streaming
                        </span>
                      </div>
                      <ChatMarkdown content={streamText} isStreaming />
                      <span className="ml-0.5 inline-block h-4 w-1.5 animate-pulse rounded-sm bg-primary/70 align-middle" />
                    </div>
                  </BubbleContent>
                </Bubble>
              </MessageContent>
            </Message>
          )}
        </MessageGroup>

        {streamError && (
          <Alert variant="destructive" aria-live="polite" className="relative">
            <AlertCircle className="size-4" />
            <AlertTitle>Response interrupted</AlertTitle>
            <AlertDescription className="mt-1 space-y-2">
              <p>{streamError}</p>
              <div className="flex flex-wrap items-center gap-2">
                {onRetry && (
                  <Button
                    size="xs"
                    variant="outline"
                    onClick={onRetry}
                    className="gap-1"
                  >
                    <RotateCcw className="size-3" />
                    Retry
                  </Button>
                )}
                <span className="text-[11px] text-muted-foreground">
                  Your message is preserved. You can retry or reload the page.
                </span>
              </div>
            </AlertDescription>
            {onDismissError && (
              <button
                type="button"
                onClick={onDismissError}
                aria-label="Dismiss error"
                className="absolute top-2.5 right-2.5 rounded-md p-1 text-muted-foreground hover:bg-muted hover:text-foreground"
              >
                <X className="size-3.5" />
              </button>
            )}
          </Alert>
        )}

        <div ref={bottomRef} />
      </div>
    </ScrollArea>
  );
}
