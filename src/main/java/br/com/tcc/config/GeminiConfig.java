package br.com.tcc.config;

import dev.ai4j.openai4j.OpenAiHttpException;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.Assert;

import java.io.IOException;
import java.time.Duration;

@Configuration
public class GeminiConfig {
    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai/";

    @Bean
    public ChatLanguageModel geminiChatModel(@Value("${gemini.api.key}") String apiKey,
                                             @Value("${gemini.model.name}") String modelName,
                                             @Value("${GEMINI_FALLBACK_MODEL:}") String reserva) {
        if (apiKey.isBlank()) return mensagens -> {
            throw new IllegalStateException("IA não configurada. O balanço local está disponível.");
        };
        var principal = cliente(apiKey, modelName);
        var alternativo = reserva.isBlank() || reserva.equals(modelName) ? principal : cliente(apiKey,reserva);
        return comRecuperacao(principal,alternativo);
    }

    private ChatLanguageModel cliente(String apiKey,String modelName) {
        return OpenAiChatModel.builder()
                .baseUrl(GEMINI_BASE_URL)
                .apiKey(apiKey.trim())
                .modelName(modelName)
                .temperature(0.7)
                .maxTokens(2048)
                .timeout(Duration.ofSeconds(20))
                .maxRetries(0)
                .build();
        
    }

    static ChatLanguageModel comRecuperacao(ChatLanguageModel cliente, ChatLanguageModel reserva) {
        return mensagens -> {
            for (int tentativa = 0; ; tentativa++) {
                try {
                    return (tentativa==0 ? cliente : reserva).generate(mensagens);
                } catch (RuntimeException erro) {
                    boolean temporario = false;
                    for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
                        if (causa instanceof OpenAiHttpException http) {
                            temporario = http.code() >= 500 && http.code() <= 504;
                            break;
                        }
                        if (causa instanceof IOException) temporario = true;
                    }
                    if (!temporario || tentativa > 0) {
                        throw new IllegalStateException(temporario
                                ? "O serviço de IA está temporariamente indisponível. Tente novamente em instantes."
                                : "Não foi possível concluir a consulta. Verifique a configuração e a cota do Gemini.");
                    }
                    try {
                        Thread.sleep(1200);
                    } catch (InterruptedException interrompida) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Consulta interrompida.");
                    }
                }
            }
        };
    }
}
