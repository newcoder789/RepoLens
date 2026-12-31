package com.example.backend.services.ai;

import java.util.Objects;

import org.springframework.stereotype.Component;

/**
 * Builds the prompts sent to OpenAI-compatible chat models.
 *
 * <p>Uses literal placeholder replacement instead of {@link String#formatted}
 * so {@code %} tokens inside retrieved code chunks or user questions never
 * trigger {@code MissingFormatArgumentException}.
 */
@Component
public class ChatPromptBuilder {

    private static final String SYSTEM_TEMPLATE = """
            You are RepoLens, an expert assistant for the {{repo}} codebase.
            Answer using ONLY the provided code context.
            If the context is insufficient, say you are unsure.
            Cite file paths and line ranges when relevant.
            Be concise and technical.
            """;

    private static final String USER_TEMPLATE = """
            Code context:
            {{context}}

            User question:
            {{question}}
            """;

    public String systemPrompt(String repositoryFullName) {
        String safeRepo = Objects.requireNonNullElse(repositoryFullName, "this");
        return SYSTEM_TEMPLATE.replace("{{repo}}", safeRepo);
    }

    public String userPrompt(String codeContext, String question) {
        String safeContext = Objects.requireNonNullElse(codeContext, "");
        String safeQuestion = Objects.requireNonNullElse(question, "");
        return USER_TEMPLATE
                .replace("{{context}}", safeContext)
                .replace("{{question}}", safeQuestion);
    }
}
