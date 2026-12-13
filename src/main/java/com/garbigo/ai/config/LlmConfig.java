package com.garbigo.ai.config;

import com.garbigo.ai.llm.AnthropicClient;
import com.garbigo.ai.llm.LlmClient;
import com.garbigo.ai.llm.OpenAiCompatibleClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmConfig {

    @Bean
    LlmClient llmClient(AiProperties props) {
        String provider = props.llm().provider() == null ? "anthropic" : props.llm().provider().trim().toLowerCase();
        return switch (provider) {
            case "openai", "openai-compatible", "gemini", "groq", "ollama", "openrouter" ->
                    new OpenAiCompatibleClient(props.llm());
            default -> new AnthropicClient(props.llm());
        };
    }
}
