package br.com.tcc.service.ti;

import br.com.tcc.dto.Dtos.ChatResponse;
import br.com.tcc.dto.Dtos.TicketRequest;
import br.com.tcc.model.Ticket;
import br.com.tcc.service.ti.TicketRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.message.ChatMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Serviço de IA para o setor de TI.
 *
 * Funcionalidades:
 * - Classificar tickets automaticamente (categoria + prioridade)
 * - Sugerir soluções para chamados conhecidos
 * - Responder dúvidas técnicas
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TiService {

    private final ChatLanguageModel chatModel;
    private final TicketRepository ticketRepository;
    private final br.com.tcc.service.Empresa empresa;
    private final ObjectMapper objectMapper;

    // ── System Prompt do Agente de TI ──────────────────────
    private static final String SYSTEM_PROMPT = """
            Você é um assistente de TI especializado em suporte técnico corporativo.
            
            Você é capaz de:
            - Classificar chamados técnicos por categoria e prioridade
            - Sugerir soluções para problemas comuns de TI
            - Ajudar a documentar tickets de suporte
            - Orientar usuários em problemas de hardware, software, rede e acesso
            
            Categorias de ticket que você conhece:
            - HARDWARE: computador, impressora, monitor, teclado, mouse
            - SOFTWARE: programa, sistema, instalação, erro, travamento
            - REDE: internet, wi-fi, VPN, acesso remoto, lentidão
            - ACESSO: senha, login, permissão, e-mail, conta bloqueada
            - OUTRO: qualquer problema não enquadrado acima
            
            Prioridades:
            - CRITICA: sistema parado, indisponibilidade total, perda de dados
            - ALTA: impacta trabalho de vários usuários ou deadline próximo
            - MEDIA: impacta trabalho individual, mas há solução alternativa
            - BAIXA: dúvida, melhoria, problema cosmético
            
            Regras:
            - Sempre responda em português brasileiro
            - Seja técnico mas acessível
            - Quando classificar um ticket, use exatamente os termos acima
            """;

    // System Prompt especial para classificação estruturada (retorna JSON)
    private static final String SYSTEM_PROMPT_CLASSIFICACAO = """
            Você é um classificador de tickets de TI. Analise o ticket e retorne
            APENAS um JSON válido, sem texto adicional, sem markdown, sem ```json.
            
            Formato exato que deve retornar:
            {
              "categoria": "HARDWARE|SOFTWARE|REDE|ACESSO|OUTRO",
              "prioridade": "CRITICA|ALTA|MEDIA|BAIXA",
              "sugestao": "descrição da solução sugerida em até 3 frases"
            }
            """;

    /**
     * Chat livre com o agente de TI.
     */
    public ChatResponse processar(String mensagem, String dadosExtra) {
        try {
            List<ChatMessage> msgs = new ArrayList<>();
            msgs.add(SystemMessage.from(SYSTEM_PROMPT));

            String conteudo = dadosExtra != null && !dadosExtra.isBlank()
                    ? mensagem + "\n\nContexto adicional:\n" + dadosExtra
                    : mensagem;

            msgs.add(UserMessage.from(conteudo));

            var resultado = chatModel.generate(msgs);
            return ChatResponse.texto(resultado.content().text());

        } catch (Exception e) {
            log.error("[TI] Erro no chat: {}", e.getMessage());
            return ChatResponse.erro("Erro ao conectar com a IA: " + e.getMessage());
        }
    }

    /**
     * Cria um ticket classificando-o automaticamente com IA.
     *
     * Fluxo:
     * 1. Recebe título + descrição do usuário
     * 2. Envia para o Gemini classificar (retorna JSON)
     * 3. Salva o ticket no banco H2 com os dados da IA
     * 4. Retorna confirmação
     */
    public ChatResponse criarTicketComIA(TicketRequest req) {
        try {
            // Pede ao Gemini para classificar — retorna JSON
            List<ChatMessage> msgs = new ArrayList<>();
            msgs.add(SystemMessage.from(SYSTEM_PROMPT_CLASSIFICACAO));
            msgs.add(UserMessage.from(
                "Título: " + req.getTitulo() + "\nDescrição: " + req.getDescricao()
            ));

            String jsonResposta = chatModel.generate(msgs).content().text();
            log.debug("[TI] JSON da IA: {}", jsonResposta);

            // Faz o parse do JSON retornado pela IA
            Map<String, String> classificacao = parseJsonSeguro(jsonResposta);

            // Cria e salva o ticket no banco
            Ticket ticket = new Ticket();
            ticket.setProprietario(empresa.dono());
            ticket.setTitulo(req.getTitulo());
            ticket.setDescricao(req.getDescricao());
            ticket.setSolicitante(req.getSolicitante());
            ticket.setCategoria(classificacao.getOrDefault("categoria", "OUTRO"));
            ticket.setPrioridade(classificacao.getOrDefault("prioridade", "MEDIA"));
            ticket.setSugestaoIA(classificacao.getOrDefault("sugestao", ""));

            Ticket salvo = ticketRepository.save(ticket);

            // Monta resposta amigável para o usuário
            String resposta = """
                    ✅ Ticket #%d criado com sucesso!
                    
                    📋 **Categoria:** %s
                    🚨 **Prioridade:** %s
                    
                    💡 **Sugestão da IA:**
                    %s
                    """.formatted(
                    salvo.getId(),
                    salvo.getCategoria(),
                    salvo.getPrioridade(),
                    salvo.getSugestaoIA()
            );

            return ChatResponse.texto(resposta);

        } catch (Exception e) {
            log.error("[TI] Erro ao criar ticket: {}", e.getMessage());
            return ChatResponse.erro("Erro ao criar ticket: " + e.getMessage());
        }
    }

    /**
     * Lista todos os tickets salvos no banco.
     */
    public List<Ticket> listarTickets() {
        return ticketRepository.findByProprietarioOrderByDataCriacaoDesc(empresa.dono());
    }

    /**
     * Tenta fazer parse do JSON retornado pela IA.
     * A IA às vezes adiciona texto antes/depois — limpamos isso.
     */
    @SuppressWarnings("unchecked")
    private Map<String, String> parseJsonSeguro(String texto) {
        try {
            // Remove possíveis marcadores markdown que a IA adiciona
            String limpo = texto.replaceAll("```json", "")
                               .replaceAll("```", "")
                               .trim();

            // Extrai só o JSON (entre { e })
            int inicio = limpo.indexOf('{');
            int fim    = limpo.lastIndexOf('}');
            if (inicio >= 0 && fim > inicio) {
                limpo = limpo.substring(inicio, fim + 1);
            }

            return objectMapper.readValue(limpo, Map.class);
        } catch (Exception e) {
            log.warn("[TI] Falha ao parsear JSON da IA, usando valores padrão");
            return Map.of("categoria", "OUTRO", "prioridade", "MEDIA",
                          "sugestao", "Classificação manual necessária.");
        }
    }
}
