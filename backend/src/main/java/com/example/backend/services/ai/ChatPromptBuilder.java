package com.example.backend.services.ai;

import java.util.Objects;

import org.springframework.stereotype.Component;

/**
 * Builds the prompts sent to OpenAI-compatible chat models.
 *
 * <p>Uses direct string assembly instead of {@link String#formatted} or chained
 * {@code .replace()} calls so {@code %} tokens or literal {@code {{question}}}
 * strings inside retrieved code chunks are never altered.
 */
@Component
public class ChatPromptBuilder {

    public String systemPrompt(String repositoryFullName) {
        String safeRepo = Objects.requireNonNullElse(repositoryFullName, "this");
        return "You are RepoLens, an expert assistant for the " + safeRepo + " codebase.\n"
                + "Answer using ONLY the provided code context.\n"
                + "If the context is insufficient, say you are unsure.\n"
                + "Cite file paths and line ranges when relevant.\n"
                + "Be concise and technical.\n";
    }

    public String userPrompt(String codeContext, String question) {
        String safeContext = Objects.requireNonNullElse(codeContext, "");
        String safeQuestion = Objects.requireNonNullElse(question, "");
        return "Code context:\n" + safeContext + "\n\nUser question:\n" + safeQuestion + "\n";
    }
}
