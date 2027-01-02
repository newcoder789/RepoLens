package com.example.backend.services;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.backend.dto.ChatMessageResponse;
import com.example.backend.dto.ChatSessionResponse;
import com.example.backend.dto.CreateChatSessionRequest;
import com.example.backend.entity.ChatMessage;
import com.example.backend.entity.ChatSession;
import com.example.backend.entity.IndexStatus;
import com.example.backend.entity.MessageRole;
import com.example.backend.entity.Repository;
import com.example.backend.exceptions.BadRequestException;
import com.example.backend.exceptions.NotFoundException;
import com.example.backend.repository.ChatMessageRepository;
import com.example.backend.repository.ChatSessionRepository;
import com.example.backend.services.ai.ChatPromptBuilder;
import com.example.backend.services.ai.ChatStreamHandler;
import com.example.backend.services.ai.CitationMapper;
import com.example.backend.services.ai.CodeContextRetriever;
import com.example.backend.services.ai.RagSettings;
import lombok.RequiredArgsConstructor;

/**
 * Chat sessions and the RAG chat pipeline entry point.
 *
 * <p>{@link #streamReply} orchestrates the full flow:
 * validate → save user message → retrieve code context → build prompts → stream AI reply.
 * Each step is implemented in a dedicated class under {@code service.ai}.
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final RepoService repoService;
    private final CodeContextRetriever codeContextRetriever;
    private final ChatPromptBuilder chatPromptBuilder;
    private final ChatStreamHandler chatStreamHandler;
    private final CitationMapper citationMapper;

    private static final Pattern STALE_CHUNK_TAG = Pattern.compile("\\[C\\d+\\]");
    private static final int MAX_HISTORY_CHARS = 1200;

    @Value("${rag.min-score:0.016}")
    private double minScore;

    @Value("${rag.min-vector-score:0.74}")
    private double minVectorScore;

    @Value("${rag.hybrid.enabled:true}")
    private boolean hybridEnabled;

    @Value("${rag.memory.max-turns:6}")
    private int maxMemoryTurns;

    @Transactional
    public ChatSessionResponse createSession(UUID userId, CreateChatSessionRequest request) {
        Repository repo = repoService.requireOwned(request.repositoryId(), userId);
        if (repo.getIndexStatus() != IndexStatus.READY) {
            throw new BadRequestException("Repository must be indexed before chatting");
        }

        String title = request.title() != null && !request.title().isBlank()
                ? request.title()
                : "Chat with " + repo.getFullName();

        ChatSession session = ChatSession.builder()
                .userId(userId)
                .repositoryId(repo.getId())
                .title(title)
                .build();
        session = chatSessionRepository.save(session);
        return toSessionResponse(session);
    }

    @Transactional(readOnly = true)
    public List<ChatSessionResponse> listSessions(UUID userId, UUID repositoryId) {
        repoService.requireOwned(repositoryId, userId);
        return chatSessionRepository
                .findByUserIdAndRepositoryIdOrderByCreatedAtDesc(userId, repositoryId)
                .stream()
                .map(this::toSessionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getMessages(UUID userId, UUID sessionId) {
        ChatSession session = requireSession(userId, sessionId);
        return chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(session.getId()).stream()
                .map(this::toMessageResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ChatSession requireSession(UUID userId, UUID sessionId) {
        return chatSessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new NotFoundException("Chat session not found"));
    }

    public SseEmitter streamReply(UUID userId, UUID sessionId, String userContent) {
        // 1. Ensure the session exists and the repo is indexed
        ChatSession session = requireSession(userId, sessionId);
        Repository repo = repoService.requireOwned(session.getRepositoryId(), userId);
        if (repo.getIndexStatus() != IndexStatus.READY) {
            throw new BadRequestException("Repository is not ready for chat");
        }

        // 2. Persist the user's message
        ChatMessage userMessage = chatMessageRepository.save(ChatMessage.builder()
                .sessionId(session.getId())
                .role(MessageRole.USER)
                .content(userContent)
                .build());

        // 3. RAG retrieval — find code chunks similar to the question
        var retrievedContext = codeContextRetriever.retrieve(repo.getId(), userContent);

        // 4. Confidence gate — return deterministic fallback when context is empty or below threshold
        double activeThreshold = hybridEnabled ? minScore : minVectorScore;
        if (retrievedContext.chunks().isEmpty() || retrievedContext.topScore() < activeThreshold) {
            return chatStreamHandler.streamFallback(
                    session.getId(),
                    toMessageResponse(userMessage),
                    RagSettings.INSUFFICIENT_CONTEXT_FALLBACK);
        }

        // 5. Load bounded chronological chat history from Postgres
        List<Message> history = loadRecentHistory(session.getId(), userMessage.getId());

        // 6. Build LLM prompts from retrieved chunks + question
        String systemPrompt = chatPromptBuilder.systemPrompt(repo.getFullName());
        String userPrompt = chatPromptBuilder.userPrompt(retrievedContext.chunks(), userContent);

        // 7. Stream LLM response to the client (SSE)
        if (history.isEmpty()) {
            return chatStreamHandler.stream(
                    session.getId(),
                    toMessageResponse(userMessage),
                    retrievedContext.citations(),
                    systemPrompt,
                    userPrompt);
        }
        return chatStreamHandler.stream(
                session.getId(),
                toMessageResponse(userMessage),
                retrievedContext.citations(),
                systemPrompt,
                userPrompt,
                history);
    }

    List<Message> loadRecentHistory(UUID sessionId, UUID currentUserMessageId) {
        if (maxMemoryTurns <= 0) {
            return List.of();
        }
        List<ChatMessage> recentDesc = chatMessageRepository.findBySessionIdOrderByCreatedAtDesc(
                sessionId,
                PageRequest.of(0, maxMemoryTurns + 1));
        if (recentDesc == null || recentDesc.isEmpty()) {
            return List.of();
        }

        List<ChatMessage> filtered = new ArrayList<>();
        for (ChatMessage msg : recentDesc) {
            if (currentUserMessageId != null && currentUserMessageId.equals(msg.getId())) {
                continue;
            }
            filtered.add(msg);
            if (filtered.size() >= maxMemoryTurns) {
                break;
            }
        }
        Collections.reverse(filtered);

        List<Message> messages = new ArrayList<>(filtered.size());
        for (ChatMessage msg : filtered) {
            String sanitized = sanitizeHistoryContent(msg.getContent(), msg.getRole());
            if (sanitized.isEmpty()) {
                continue;
            }
            if (msg.getRole() == MessageRole.ASSISTANT) {
                messages.add(new AssistantMessage(sanitized));
            } else {
                messages.add(new UserMessage(sanitized));
            }
        }
        return messages;
    }

    static String sanitizeHistoryContent(String content, MessageRole role) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String cleaned = content;
        if (role == MessageRole.ASSISTANT) {
            // Strip stale [C1]/[C2] tags so old citations don't confuse current-turn grounding
            cleaned = STALE_CHUNK_TAG.matcher(cleaned).replaceAll("");
        }
        cleaned = cleaned.trim();
        if (cleaned.length() > MAX_HISTORY_CHARS) {
            cleaned = cleaned.substring(0, MAX_HISTORY_CHARS) + "...";
        }
        return cleaned;
    }

    private ChatSessionResponse toSessionResponse(ChatSession session) {
        return new ChatSessionResponse(
                session.getId(),
                session.getRepositoryId(),
                session.getTitle(),
                session.getCreatedAt());
    }

    private ChatMessageResponse toMessageResponse(ChatMessage message) {
        return new ChatMessageResponse(
                message.getId(),
                message.getRole(),
                message.getContent(),
                citationMapper.fromJson(message.getCitations()),
                message.getCreatedAt());
    }
}
