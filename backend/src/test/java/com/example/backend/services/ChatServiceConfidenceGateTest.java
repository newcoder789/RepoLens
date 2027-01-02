package com.example.backend.services;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.example.backend.dto.CitationDto;
import com.example.backend.entity.ChatMessage;
import com.example.backend.entity.ChatSession;
import com.example.backend.entity.IndexStatus;
import com.example.backend.entity.MessageRole;
import com.example.backend.entity.Repository;
import com.example.backend.repository.ChatMessageRepository;
import com.example.backend.repository.ChatSessionRepository;
import com.example.backend.services.ai.ChatPromptBuilder;
import com.example.backend.services.ai.ChatStreamHandler;
import com.example.backend.services.ai.CitationMapper;
import com.example.backend.services.ai.CodeContextRetriever;
import com.example.backend.services.ai.HybridCodeRetriever.RankedChunk;
import com.example.backend.services.ai.RagSettings;
import com.example.backend.services.ai.RetrievedContext;

@ExtendWith(MockitoExtension.class)
class ChatServiceConfidenceGateTest {

    @Mock private ChatSessionRepository chatSessionRepository;
    @Mock private ChatMessageRepository chatMessageRepository;
    @Mock private RepoService repoService;
    @Mock private CodeContextRetriever codeContextRetriever;
    @Mock private ChatPromptBuilder chatPromptBuilder;
    @Mock private ChatStreamHandler chatStreamHandler;
    @Mock private CitationMapper citationMapper;

    @InjectMocks
    private ChatService chatService;

    private UUID userId;
    private UUID repoId;
    private UUID sessionId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        repoId = UUID.randomUUID();
        sessionId = UUID.randomUUID();
        ReflectionTestUtils.setField(chatService, "hybridEnabled", true);
        ReflectionTestUtils.setField(chatService, "minScore", 0.02d);
        ReflectionTestUtils.setField(chatService, "minVectorScore", 0.75d);

        ChatSession session = ChatSession.builder()
                .id(sessionId)
                .userId(userId)
                .repositoryId(repoId)
                .title("Test")
                .build();
        Repository repo = Repository.builder()
                .id(repoId)
                .userId(userId)
                .fullName("newcoder789/repolens")
                .indexStatus(IndexStatus.READY)
                .build();
        ChatMessage savedUser = ChatMessage.builder()
                .id(UUID.randomUUID())
                .sessionId(sessionId)
                .role(MessageRole.USER)
                .content("question")
                .createdAt(Instant.now())
                .build();

        when(chatSessionRepository.findByIdAndUserId(sessionId, userId)).thenReturn(Optional.of(session));
        when(repoService.requireOwned(repoId, userId)).thenReturn(repo);
        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(savedUser);
        when(citationMapper.fromJson(any())).thenReturn(List.of());
    }

    @Test
    void belowThresholdTriggersDeterministicFallbackWithoutCallingLlm() {
        List<RankedChunk> lowScoreChunks = List.of(
                new RankedChunk("c1", 0.015, "src/App.java", 1, 10, "Java", "class App {}"));
        when(codeContextRetriever.retrieve(repoId, "unrelated question"))
                .thenReturn(new RetrievedContext(List.of(), "class App {}", lowScoreChunks, 0.015));
        when(chatStreamHandler.streamFallback(eq(sessionId), any(), eq(RagSettings.INSUFFICIENT_CONTEXT_FALLBACK)))
                .thenReturn(new SseEmitter());

        chatService.streamReply(userId, sessionId, "unrelated question");

        verify(chatStreamHandler).streamFallback(eq(sessionId), any(), eq(RagSettings.INSUFFICIENT_CONTEXT_FALLBACK));
        verify(chatStreamHandler, never()).stream(any(), any(), any(), any(), any());
        verify(chatPromptBuilder, never()).systemPrompt(any());
    }

    @Test
    void emptyChunksTriggersDeterministicFallbackWithoutCallingLlm() {
        when(codeContextRetriever.retrieve(repoId, "missing"))
                .thenReturn(new RetrievedContext(List.of(), "", List.of(), 0.0));
        when(chatStreamHandler.streamFallback(eq(sessionId), any(), eq(RagSettings.INSUFFICIENT_CONTEXT_FALLBACK)))
                .thenReturn(new SseEmitter());

        chatService.streamReply(userId, sessionId, "missing");

        verify(chatStreamHandler).streamFallback(eq(sessionId), any(), eq(RagSettings.INSUFFICIENT_CONTEXT_FALLBACK));
        verify(chatStreamHandler, never()).stream(any(), any(), any(), any(), any());
    }

    @Test
    void aboveThresholdCallsLlmStreamWithCitations() {
        List<RankedChunk> chunks = List.of(
                new RankedChunk("c1", 0.032, "src/App.java", 10, 25, "Java", "class App {}"));
        List<CitationDto> citations = List.of(new CitationDto("src/App.java", 10, 25, "Java"));
        when(codeContextRetriever.retrieve(repoId, "how does App work?"))
                .thenReturn(new RetrievedContext(citations, "class App {}", chunks, 0.032));
        when(chatPromptBuilder.systemPrompt("newcoder789/repolens")).thenReturn("SYS");
        when(chatPromptBuilder.userPrompt(chunks, "how does App work?")).thenReturn("USR");
        when(chatStreamHandler.stream(eq(sessionId), any(), eq(citations), eq("SYS"), eq("USR")))
                .thenReturn(new SseEmitter());

        chatService.streamReply(userId, sessionId, "how does App work?");

        verify(chatStreamHandler).stream(eq(sessionId), any(), eq(citations), eq("SYS"), eq("USR"));
        verify(chatStreamHandler, never()).streamFallback(any(), any(), any());
    }
}
