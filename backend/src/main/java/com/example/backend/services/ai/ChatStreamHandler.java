package com.example.backend.services.ai;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.backend.dto.ChatMessageResponse;
import com.example.backend.dto.CitationDto;
import com.example.backend.entity.ChatMessage;
import com.example.backend.entity.MessageRole;
import com.example.backend.repository.ChatMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Generation step: call OpenAI via Spring AI and stream tokens to the browser over SSE.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChatStreamHandler {

    private final ChatModel chatModel;
    private final ChatMessageRepository chatMessageRepository;
    private final CitationMapper citationMapper;

    public SseEmitter stream(
            UUID sessionId,
            ChatMessageResponse savedUserMessage,
            List<CitationDto> citations,
            String systemPrompt,
            String userPrompt) {
        return stream(sessionId, savedUserMessage, citations, systemPrompt, userPrompt, List.of());
    }

    public SseEmitter stream(
            UUID sessionId,
            ChatMessageResponse savedUserMessage,
            List<CitationDto> citations,
            String systemPrompt,
            String userPrompt,
            List<Message> historyMessages) {

        SseEmitter emitter = new SseEmitter(RagSettings.STREAM_TIMEOUT_MS);
        StringBuilder fullReply = new StringBuilder();

        try {
            emitter.send(SseEmitter.event()
                    .name("user_message")
                    .data(savedUserMessage));

            var promptSpec = ChatClient.builder(chatModel)
                    .build()
                    .prompt()
                    .system(systemPrompt);

            if (historyMessages != null && !historyMessages.isEmpty()) {
                promptSpec = promptSpec.messages(historyMessages);
            }

            promptSpec
                    .user(userPrompt)
                    .stream()
                    .content()
                    .doOnNext(token -> appendToken(emitter, fullReply, token))
                    .doOnError(err -> handleStreamError(emitter, sessionId, err))
                    .doOnComplete(() -> completeStream(
                            emitter, sessionId, fullReply, citations))
                    .subscribe();
        } catch (Exception ex) {
            handleStreamError(emitter, sessionId, ex);
        }

        return emitter;
    }

    public SseEmitter streamFallback(
            UUID sessionId,
            ChatMessageResponse savedUserMessage,
            String fallbackText) {

        SseEmitter emitter = new SseEmitter(RagSettings.STREAM_TIMEOUT_MS);
        try {
            emitter.send(SseEmitter.event()
                    .name("user_message")
                    .data(savedUserMessage));
            emitter.send(SseEmitter.event()
                    .name("token")
                    .data(fallbackText, MediaType.APPLICATION_JSON));
            completeStream(emitter, sessionId, new StringBuilder(fallbackText), List.of());
        } catch (Exception ex) {
            handleStreamError(emitter, sessionId, ex);
        }
        return emitter;
    }

    private void handleStreamError(SseEmitter emitter, UUID sessionId, Throwable err) {
        String msg = err.getMessage() != null && !err.getMessage().isBlank()
                ? err.getMessage()
                : "Failed to generate AI response";
        log.warn("Chat stream error for session {}: {}", sessionId, msg);
        try {
            emitter.send(SseEmitter.event()
                    .name("error")
                    .data(Map.of("message", msg), MediaType.APPLICATION_JSON));
            emitter.complete();
        } catch (Exception sendEx) {
            emitter.completeWithError(err);
        }
    }

    private void appendToken(SseEmitter emitter, StringBuilder fullReply, String token) {
        fullReply.append(token);
        try {
            emitter.send(SseEmitter.event()
                    .name("token")
                    .data(token, MediaType.APPLICATION_JSON));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void completeStream(
            SseEmitter emitter,
            UUID sessionId,
            StringBuilder fullReply,
            List<CitationDto> citations) {
        try {
            ChatMessage assistant = chatMessageRepository.save(ChatMessage.builder()
                    .sessionId(sessionId)
                    .role(MessageRole.ASSISTANT)
                    .content(fullReply.toString())
                    .citations(citationMapper.toJson(citations))
                    .build());

            emitter.send(SseEmitter.event()
                    .name("assistant_message")
                    .data(toMessageResponse(assistant)));
            emitter.send(SseEmitter.event().name("done").data("[DONE]"));
            emitter.complete();
        } catch (Exception ex) {
            emitter.completeWithError(ex);
        }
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
