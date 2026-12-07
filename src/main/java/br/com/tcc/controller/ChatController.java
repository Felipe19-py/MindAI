package br.com.tcc.controller;

import br.com.tcc.dto.Dtos.ChatRequest;
import br.com.tcc.dto.Dtos.ChatResponse;
import br.com.tcc.dto.Dtos.TicketRequest;
import br.com.tcc.model.Ticket;
import br.com.tcc.service.ArquivoService;
import br.com.tcc.service.financeiro.FinanceiroService;
import br.com.tcc.service.rh.RhService;
import br.com.tcc.service.ti.TiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Locale;

/**
 * Controller REST — recebe requisições do frontend (JavaScript/fetch)
 * e devolve JSON.
 *
 * @RestController = @Controller + @ResponseBody
 * Significa: todos os métodos retornam JSON automaticamente.
 *
 * @RequestMapping("/api") → todas as rotas começam com /api
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ChatController {

    private final RhService         rhService;
    private final TiService         tiService;
    private final FinanceiroService financeiroService;
    private final ArquivoService    arquivoService;

    // ═══════════════════════════════════════════════════════
    // ENDPOINT UNIFICADO DE CHAT
    // ═══════════════════════════════════════════════════════

    /**
     * Endpoint principal de chat.
     * O frontend envia: { mensagem, setor, dadosExtra }
     * O backend roteia para o serviço correto baseado no setor.
     *
     * POST /api/chat
     */
    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        

        ChatResponse resposta = switch (request.getSetor().toUpperCase()) {
            case "RH"         -> rhService.processar(request.getMensagem(), request.getDadosExtra());
            case "TI"         -> tiService.processar(request.getMensagem(), request.getDadosExtra());
            case "FINANCEIRO" -> financeiroService.processar(request.getMensagem(), request.getDadosExtra());
            default           -> ChatResponse.erro("Setor inválido: " + request.getSetor());
        };

        return ResponseEntity.ok(resposta);
    }

    // ═══════════════════════════════════════════════════════
    // MÓDULO FINANCEIRO — geração de gráficos
    // ═══════════════════════════════════════════════════════

    /**
     * Gera dados para um gráfico Chart.js a partir de dados financeiros.
     * POST /api/financeiro/grafico
     */
    @PostMapping("/financeiro/grafico")
    public ResponseEntity<ChatResponse> gerarGrafico(@RequestBody ChatRequest request) {
        log.info("[API] Gerando gráfico financeiro");
        ChatResponse resposta = financeiroService.gerarGrafico(request.getMensagem());
        return ResponseEntity.ok(resposta);
    }

    // ═══════════════════════════════════════════════════════
    // MÓDULO TI — gestão de tickets
    // ═══════════════════════════════════════════════════════

    /**
     * Cria um ticket classificado automaticamente pela IA.
     * POST /api/ti/ticket
     */
    @PostMapping("/ti/ticket")
    public ResponseEntity<ChatResponse> criarTicket(@RequestBody TicketRequest request) {
        
        ChatResponse resposta = tiService.criarTicketComIA(request);
        return ResponseEntity.ok(resposta);
    }

    /**
     * Lista todos os tickets salvos no banco.
     * GET /api/ti/tickets
     */
    @GetMapping("/ti/tickets")
    public ResponseEntity<List<Ticket>> listarTickets() {
        return ResponseEntity.ok(tiService.listarTickets());
    }

    // ═══════════════════════════════════════════════════════
    // UPLOAD DE ARQUIVO
    // ═══════════════════════════════════════════════════════

    @PostMapping("/upload/{setor}")
    public ResponseEntity<ChatResponse> uploadArquivo(
            @PathVariable String setor,
            @RequestParam("arquivo") MultipartFile arquivo,
            @RequestParam(value = "instrucao", defaultValue = "Analise estes dados") String instrucao) {

        String setorNormalizado = setor.toUpperCase(Locale.ROOT);
        if (!List.of("RH", "TI", "FINANCEIRO").contains(setorNormalizado)) {
            return ResponseEntity.badRequest().body(ChatResponse.erro("Setor inválido."));
        }
        String conteudo = arquivoService.extrairTexto(arquivo);
        log.info("[API] Upload - setor: {} | {} bytes", setorNormalizado, arquivo.getSize());
        ChatResponse resposta = switch (setorNormalizado) {
            case "RH" -> rhService.processar(instrucao, conteudo);
            case "TI" -> tiService.processar(instrucao, conteudo);
            default -> financeiroService.processar(instrucao, conteudo);
        };
        return ResponseEntity.ok(resposta);
    }

    // ═══════════════════════════════════════════════════════
    // HEALTH CHECK
    // ═══════════════════════════════════════════════════════

    /** GET /api/status — verifica se a API está rodando */
    @GetMapping("/status")
    public ResponseEntity<String> status() {
        return ResponseEntity.ok("{\"status\":\"ok\",\"sistema\":\"TCC Corporativo IA\"}");
    }
}
