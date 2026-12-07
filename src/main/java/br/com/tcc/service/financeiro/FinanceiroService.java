package br.com.tcc.service.financeiro;

import br.com.tcc.dto.Dtos.ChatResponse;
import br.com.tcc.dto.Dtos.DadosGrafico;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.message.ChatMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Serviço de IA para o setor Financeiro/Economia.
 *
 * Diferenciais deste módulo:
 * - A IA pode retornar dados estruturados para gerar gráficos
 * - Realiza cálculos e análises sobre dados enviados pelo usuário
 * - Sugere visualizações adequadas para cada tipo de dado
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinanceiroService {

    private final ChatLanguageModel chatModel;
    private final ObjectMapper objectMapper;

    // ── System Prompt do Agente Financeiro ──────────────────
    private static final String SYSTEM_PROMPT = """
            Você é um assistente financeiro e economista corporativo.
            
            Você é capaz de:
            - Analisar dados financeiros enviados pelo usuário (receitas, despesas, lucros)
            - Calcular médias, totais, variações percentuais e tendências
            - Identificar padrões em séries temporais financeiras
            - Sugerir interpretações econômicas dos dados
            - Gerar relatórios financeiros resumidos
            
            Regras:
            - Sempre responda em português brasileiro
            - Use linguagem profissional mas acessível
            - Quando calcular valores, mostre o raciocínio passo a passo
            - Formate números como moeda brasileira quando apropriado (R$ X.XXX,XX)
            - Destaque pontos de atenção (queda brusca, crescimento anormal, etc.)
            - Quando perceber tendências, mencione-as claramente
            """;

    // System Prompt para geração de dados de gráfico (retorna JSON)
    private static final String SYSTEM_PROMPT_GRAFICO = """
        Você é um gerador de dados para gráficos financeiros.
        Analise os dados do usuário e retorne SOMENTE um objeto JSON válido.
        
        REGRAS OBRIGATÓRIAS:
        - Não escreva nada antes ou depois do JSON
        - Não use markdown, não use ```json
        - "labels" DEVE ser um array JSON: ["item1", "item2"]
        - "valores" DEVE ser um array JSON de números: [100, 200, 300]
        - Nunca use objeto para "valores", sempre array
        
        Formato exato (copie esta estrutura):
        {"tipo":"bar","titulo":"Titulo","labels":["Label1","Label2"],"valores":[100.0,200.0],"analise":"Analise."}
        """;

    /**
     * Chat livre com o agente financeiro.
     */
    public ChatResponse processar(String mensagem, String dadosExtra) {
        try {
            List<ChatMessage> msgs = new ArrayList<>();
            msgs.add(SystemMessage.from(SYSTEM_PROMPT));

            String conteudo = dadosExtra != null && !dadosExtra.isBlank()
                    ? mensagem + "\n\nDados financeiros fornecidos:\n" + dadosExtra
                    : mensagem;

            msgs.add(UserMessage.from(conteudo));

            var resultado = chatModel.generate(msgs);
            return ChatResponse.texto(resultado.content().text());

        } catch (Exception e) {
            log.error("[FIN] Erro no chat: {}", e.getMessage());
            return ChatResponse.erro("Erro ao conectar com a IA: " + e.getMessage());
        }
    }

    /**
     * Gera dados para um gráfico Chart.js a partir de dados do usuário.
     *
     * Fluxo:
     * 1. Envia os dados para a IA com prompt específico
     * 2. IA retorna JSON com labels, valores e tipo de gráfico
     * 3. Frontend usa esse JSON para desenhar com Chart.js
     */
    public ChatResponse gerarGrafico(String dados) {
        try {
            List<ChatMessage> msgs = new ArrayList<>();
            msgs.add(SystemMessage.from(SYSTEM_PROMPT_GRAFICO));
            msgs.add(UserMessage.from(
                "Gere um gráfico adequado para estes dados financeiros:\n" + dados
            ));

            String jsonResposta = chatModel.generate(msgs).content().text();
            log.debug("[FIN] JSON gráfico: {}", jsonResposta);

            // Parse do JSON
            Map<String, Object> graficoMap = parseJsonSeguro(jsonResposta);

            // Monta o objeto DadosGrafico
            DadosGrafico dadosGrafico = montarDadosGrafico(graficoMap);

            // Analise textual que acompanha o gráfico
            String analise = (String) graficoMap.getOrDefault("analise",
                    "Gráfico gerado com base nos dados fornecidos.");

            return ChatResponse.comGrafico(analise, dadosGrafico);

        } catch (Exception e) {
            log.error("[FIN] Erro ao gerar gráfico: {}", e.getMessage());
            // Fallback: tenta resposta textual
            return processar("Analise estes dados financeiros e calcule as principais métricas:", dados);
        }
    }

    /**
     * Monta o objeto DadosGrafico a partir do Map retornado pela IA.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private DadosGrafico montarDadosGrafico(Map<String, Object> map) {
        String tipo   = String.valueOf(map.getOrDefault("tipo", "bar"));
        String titulo = String.valueOf(map.getOrDefault("titulo", "Análise Financeira"));

        String[] labels = extrairLabels(map.get("labels"));
        double[] valores = extrairValores(map.get("valores"));

        int tam = Math.min(labels.length, valores.length);
        if (tam == 0) tam = labels.length;
        labels  = Arrays.copyOf(labels,  tam);
        valores = Arrays.copyOf(valores, tam);

        return new DadosGrafico(tipo, titulo, labels, valores, gerarCores(tam));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private String[] extrairLabels(Object raw) {
        if (raw == null) return new String[0];
        if (raw instanceof List) {
            List<?> list = (List<?>) raw;
            return list.stream().map(Object::toString).toArray(String[]::new);

        }
        if (raw instanceof Map) {
            Map<String, Object> m = (Map<String, Object>) raw;
            return m.values().stream().map(Object::toString).toArray(String[]::new);
        }
        return new String[0];
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private double[] extrairValores(Object raw) {
        if (raw == null) return new double[0];
        if (raw instanceof List) {
            List list = (List) raw;
            double[] resultado = new double[list.size()];
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                if (item instanceof Number) {
                    resultado[i] = ((Number) item).doubleValue();
                } else if (item instanceof Map) {
                    Map<String, Object> m = (Map<String, Object>) item;
                    Object val = m.values().stream()
                            .filter(v -> v instanceof Number).findFirst().orElse(0);
                    resultado[i] = ((Number) val).doubleValue();
                } else {
                    try { resultado[i] = Double.parseDouble(item.toString().replaceAll("[^0-9.-]", "")); }
                    catch (Exception ex) { resultado[i] = 0; }
                }
            }
            return resultado;
        }
        if (raw instanceof Map) {
            Map<String, Object> m = (Map<String, Object>) raw;
            return m.values().stream().mapToDouble(v -> {
                if (v instanceof Number) return ((Number) v).doubleValue();
                try { return Double.parseDouble(v.toString().replaceAll("[^0-9.-]", "")); }
                catch (Exception ex) { return 0; }
            }).toArray();
        }
        return new double[0];
    }

    /**
     * Gera um conjunto de cores harmoniosas para o Chart.js.
     */
    private String[] gerarCores(int quantidade) {
        String[] paleta = {
            "rgba(54, 162, 235, 0.8)",   // azul
            "rgba(255, 99, 132, 0.8)",   // vermelho
            "rgba(75, 192, 192, 0.8)",   // verde-água
            "rgba(255, 206, 86, 0.8)",   // amarelo
            "rgba(153, 102, 255, 0.8)",  // roxo
            "rgba(255, 159, 64, 0.8)",   // laranja
            "rgba(199, 199, 199, 0.8)",  // cinza
        };
        String[] resultado = new String[quantidade];
        for (int i = 0; i < quantidade; i++) {
            resultado[i] = paleta[i % paleta.length];
        }
        return resultado;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonSeguro(String texto) {
        try {
            String limpo = texto.replaceAll("```json", "")
                               .replaceAll("```", "")
                               .trim();
            int inicio = limpo.indexOf('{');
            int fim    = limpo.lastIndexOf('}');
            if (inicio >= 0 && fim > inicio) {
                limpo = limpo.substring(inicio, fim + 1);
            }
            return objectMapper.readValue(limpo, Map.class);
        } catch (Exception e) {
            log.warn("[FIN] Falha ao parsear JSON do gráfico");
            return Map.of("tipo", "bar", "titulo", "Dados",
                          "labels", List.of(), "valores", List.of(),
                          "analise", "Não foi possível gerar o gráfico.");
        }
    }
}
