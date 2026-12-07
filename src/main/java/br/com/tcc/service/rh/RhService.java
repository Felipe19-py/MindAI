package br.com.tcc.service.rh;

import br.com.tcc.dto.Dtos.ChatResponse;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.message.ChatMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Serviço de IA para o setor de Recursos Humanos.
 *
 * Como funciona a integração com IA:
 * ──────────────────────────────────
 * 1. SystemMessage → "personalidade" do agente (quem ele é, o que sabe fazer)
 * 2. UserMessage   → mensagem do usuário + dados enviados
 * 3. chatModel.generate(mensagens) → envia tudo para o Gemini
 * 4. Retorna a resposta em texto
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RhService {

    // O Spring injeta automaticamente o bean criado em GeminiConfig
    private final ChatLanguageModel chatModel;

    /**
     * Prompt de sistema do agente de RH.
     *
     * O System Prompt define o "papel" da IA.
     * Quanto mais específico, melhor a resposta.
     */
    private static final String SYSTEM_PROMPT = """
            Você é um assistente especializado em Recursos Humanos de uma empresa.
            Seu papel é analisar dados de funcionários, gerar insights e relatórios.
            
            Você é capaz de:
            - Analisar planilhas e relatórios de funcionários (enviados como texto)
            - Identificar padrões de rotatividade, absenteísmo e desempenho
            - Sugerir ações para retenção de talentos
            - Gerar relatórios resumidos em português
            - Calcular médias de salários, tempo de empresa e desempenho
            
            Regras importantes:
            - Sempre responda em português brasileiro
            - Seja objetivo e profissional
            - Quando houver dados numéricos, apresente em tabelas simples
            - Se perceber algo preocupante nos dados (ex: alta rotatividade), alerte o usuário
            - Nunca invente dados que não foram fornecidos
            
            Se o usuário enviar dados de funcionários (CSV, tabela ou texto),
            analise-os e forneça insights relevantes para o setor de RH.
            """;

    /**
     * Processa uma mensagem do usuário do setor de RH.
     *
     * @param mensagem   Pergunta ou instrução do usuário
     * @param dadosExtra Dados colados (planilha, relatório em texto)
     * @return ChatResponse com a análise da IA
     */
    public ChatResponse processar(String mensagem, String dadosExtra) {
        try {
            // Monta a lista de mensagens que será enviada ao Gemini
            List<ChatMessage> mensagens = new ArrayList<>();

            // 1. Adiciona o contexto do agente (System Prompt)
            mensagens.add(SystemMessage.from(SYSTEM_PROMPT));

            // 2. Monta a mensagem do usuário, incluindo dados extras se houver
            String conteudoUsuario = mensagem;
            if (dadosExtra != null && !dadosExtra.isBlank()) {
                conteudoUsuario = """
                        %s
                        
                        Dados fornecidos pelo usuário:
                        ─────────────────────────────
                        %s
                        """.formatted(mensagem, dadosExtra);
            }

            mensagens.add(UserMessage.from(conteudoUsuario));

            // 3. Envia para o Gemini e aguarda resposta
            log.debug("[RH] Enviando mensagem para Gemini: {}", mensagem);
            var resultado = chatModel.generate(mensagens);
            String resposta = resultado.content().text();

            log.debug("[RH] Resposta recebida com {} caracteres", resposta.length());
            return ChatResponse.texto(resposta);

        } catch (Exception e) {
            log.error("[RH] Erro ao processar com IA: {}", e.getMessage());
            return ChatResponse.erro("Erro ao conectar com a IA: " + e.getMessage());
        }
    }

    /**
     * Analisa especificamente uma lista de funcionários em formato texto/CSV.
     * Exemplo de uso: usuário cola uma planilha e pede análise.
     */
    public ChatResponse analisarFuncionarios(String dadosFuncionarios) {
        String mensagem = """
                Analise os dados de funcionários abaixo e forneça:
                1. Resumo geral (total, média salarial, média de desempenho)
                2. Funcionários com desempenho abaixo da média (se houver)
                3. Distribuição por departamento
                4. 3 insights ou recomendações para o RH
                
                Dados:
                """ + dadosFuncionarios;

        return processar(mensagem, null);
    }

    /**
     * Gera sugestão de prompt para análise de rotatividade.
     */
    public ChatResponse analisarRotatividade(String dados) {
        return processar(
            "Analise a rotatividade de funcionários nestes dados e sugira estratégias de retenção:",
            dados
        );
    }
}
