package com.example.backend.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.domain.Pageable;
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
import com.example.backend.services.ai.RetrievedContext;

@ExtendWith(MockitoExtension.class)
class ChatServiceMemoryTest {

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
        ReflectionTestUtils.setField(chatService, "minScore", 0.016d);
        ReflectionTestUtils.setField(chatService, "maxMemoryTurns", 6);
    }

    @Test
    void loadRecentHistoryReturnsChronologicalMessagesAndStripsStaleCitations() {
        UUID currentMsgId = UUID.randomUUID();
        ChatMessage currentUser = msg(currentMsgId, MessageRole.USER, "now explain error handling in it");
        ChatMessage prevAssistant = msg(UUID.randomUUID(), MessageRole.ASSISTANT,
                "It returns SseEmitter [C1] and handles %s safely [C2].");
        ChatMessage prevUser = msg(UUID.randomUUID(), MessageRole.USER, "what does streamReply return?");

        // Repository returns newest-first (DESC)
        when(chatMessageRepository.findBySessionIdOrderByCreatedAtDesc(eq(sessionId), any(Pageable.class)))
                .thenReturn(List.of(currentUser, prevAssistant, prevUser));

        List<Message> history = chatService.loadRecentHistory(sessionId, currentMsgId);

        assertEquals(2, history.size());
        assertInstanceOf(UserMessage.class, history.get(0));
        assertEquals("what does streamReply return?", history.get(0).getText());

        assertInstanceOf(AssistantMessage.class, history.get(1));
        assertFalse(history.get(1).getText().contains("[C1]"));
        assertFalse(history.get(1).getText().contains("[C2]"));
        assertTrue(history.get(1).getText().contains("handles %s safely"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void streamReplyPassesChronologicalHistoryToStreamHandler() {
        UUID currentMsgId = UUID.randomUUID();
        ChatSession session = ChatSession.builder().id(sessionId).userId(userId).repositoryId(repoId).build();
        Repository repo = Repository.builder().id(repoId).userId(userId).fullName("newcoder789/repolens").indexStatus(IndexStatus.READY).build();
        ChatMessage currentUser = msg(currentMsgId, MessageRole.USER, "what does that function return?");
        ChatMessage prevUser = msg(UUID.randomUUID(), MessageRole.USER, "where is streamReply?");
        ChatMessage prevAssistant = msg(UUID.randomUUID(), MessageRole.ASSISTANT, "In ChatService.java [C1].");

        when(chatSessionRepository.findByIdAndUserId(sessionId, userId)).thenReturn(Optional.of(session));
        when(repoService.requireOwned(repoId, userId)).thenReturn(repo);
        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(currentUser);
        when(citationMapper.fromJson(any())).thenReturn(List.of());
        when(chatMessageRepository.findBySessionIdOrderByCreatedAtDesc(eq(sessionId), any(Pageable.class)))
                .thenReturn(List.of(currentUser, prevAssistant, prevUser));

        List<RankedChunk> chunks = List.of(new RankedChunk("c1", 0.03, "ChatService.java", 95, 130, "Java", "public SseEmitter streamReply(...)"));
        List<CitationDto> citations = List.of(new CitationDto("ChatService.java", 95, 130, "Java"));
        when(codeContextRetriever.retrieve(repoId, "where is streamReply? what does that function return?"))
                .thenReturn(new RetrievedContext(citations, "code", chunks, 0.03));
        when(chatPromptBuilder.systemPrompt("newcoder789/repolens")).thenReturn("SYS");
        when(chatPromptBuilder.userPrompt(chunks, "what does that function return?")).thenReturn("USR");
        when(chatStreamHandler.stream(eq(sessionId), any(), eq(citations), eq("SYS"), eq("USR"), any()))
                .thenReturn(new SseEmitter());

        chatService.streamReply(userId, sessionId, "what does that function return?");

        ArgumentCaptor<List<Message>> historyCaptor = ArgumentCaptor.forClass(List.class);
        verify(chatStreamHandler).stream(eq(sessionId), any(), eq(citations), eq("SYS"), eq("USR"), historyCaptor.capture());
        assertEquals(2, historyCaptor.getValue().size());
        assertEquals("where is streamReply?", historyCaptor.getValue().get(0).getText());
        assertEquals("In ChatService.java .", historyCaptor.getValue().get(1).getText());
    }

    private ChatMessage msg(UUID id, MessageRole role, String content) {
        return ChatMessage.builder()
                .id(id)
                .sessionId(sessionId)
                .role(role)
                .content(content)
                .createdAt(Instant.now())
                .build();
    }
}
