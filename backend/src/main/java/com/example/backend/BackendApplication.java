package com.example.backend;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class BackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(BackendApplication.class, args);
	}
	@Bean
	@ConditionalOnProperty(name = "app.ai.startup-test", havingValue = "true")
    CommandLineRunner testAiModels(ChatModel chatModel, EmbeddingModel embeddingModel) {
        return args -> {
            // 1. Test reasoning / chat model
            String reply = chatModel.call("Reply with just the word OK.");
            System.out.println("CHAT TEST: " + reply);

            // 2. Test embedding model
            EmbeddingResponse emb = embeddingModel.embedForResponse(java.util.List.of("hello world"));
            int dimensions = emb.getResult().getOutput().length;
            System.out.println("EMBEDDING TEST: vector length = " + dimensions);
        };
    }

}
 