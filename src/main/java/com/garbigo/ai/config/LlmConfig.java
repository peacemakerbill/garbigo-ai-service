package com.garbigo.ai.config;

import com.garbigo.ai.llm.LlmRouter;
import com.garbigo.ai.settings.SettingsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmConfig {

    /** The only LlmClient. It picks the provider for every call from the administrator's settings, see LlmRouter. */
    @Bean
    LlmRouter llmRouter(AiProperties props, SettingsService settings) {
        return new LlmRouter(props, settings);
    }
}
