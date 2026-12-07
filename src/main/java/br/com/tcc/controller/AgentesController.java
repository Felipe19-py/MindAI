package br.com.tcc.controller;

import br.com.tcc.dto.AgenteDtos.CriarAgente;
import br.com.tcc.dto.AgenteDtos.MensagemPedido;
import br.com.tcc.dto.AgenteDtos.MensagemResposta;
import br.com.tcc.dto.AgenteDtos.ResumoAgente;
import br.com.tcc.service.ArquivoService;
import br.com.tcc.service.agente.AcessoAgente;
import br.com.tcc.service.agente.AgenteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/agentes")
@RequiredArgsConstructor
public class AgentesController {
    private final AgenteService agentes;
    private final AcessoAgente acesso;
    private final ArquivoService arquivos;

    @GetMapping
    public List<ResumoAgente> listar(HttpServletRequest requisicao, HttpServletResponse resposta) {
        return agentes.listar(acesso.proprietario(requisicao, resposta));
    }

    @PostMapping
    public ResponseEntity<ResumoAgente> criar(@Valid @RequestBody CriarAgente dados,
                                             HttpServletRequest requisicao, HttpServletResponse resposta) {
        acesso.validarRequisicao(requisicao);
        ResumoAgente agente = agentes.criar(acesso.proprietario(requisicao, resposta), dados);
        return ResponseEntity.created(URI.create("/agentes/" + agente.id())).body(agente);
    }

    @GetMapping("/{id}")
    public ResumoAgente obter(@PathVariable UUID id, HttpServletRequest requisicao, HttpServletResponse resposta) {
        return agentes.obter(id, acesso.proprietario(requisicao, resposta));
    }

    @GetMapping("/{id}/mensagens")
    public List<MensagemResposta> historico(@PathVariable UUID id, HttpServletRequest requisicao, HttpServletResponse resposta) {
        return agentes.historico(id, acesso.proprietario(requisicao, resposta));
    }

    @PostMapping("/{id}/chat")
    public Map<String, List<MensagemResposta>> chat(@PathVariable UUID id, @Valid @RequestBody MensagemPedido dados,
                                                  HttpServletRequest requisicao, HttpServletResponse resposta) {
        acesso.validarRequisicao(requisicao);
        return Map.of("mensagens", agentes.conversar(id, acesso.proprietario(requisicao, resposta), dados.mensagem().strip(), null));
    }

    @PostMapping("/{id}/chat/arquivo")
    public Map<String, List<MensagemResposta>> chatArquivo(@PathVariable UUID id, @RequestParam("arquivo") MultipartFile arquivo,
            @RequestParam(value = "mensagem", defaultValue = "Analise o documento anexado.") String mensagem,
            HttpServletRequest requisicao, HttpServletResponse resposta) {
        acesso.validarRequisicao(requisicao);
        String proprietario = acesso.proprietario(requisicao, resposta);
        agentes.obter(id, proprietario);
        if (mensagem.isBlank() || mensagem.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escreva uma pergunta com até 2 mil caracteres.");
        }
        return Map.of("mensagens", agentes.conversar(id, proprietario, mensagem.strip(), arquivos.extrairTexto(arquivo)));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> erro(ResponseStatusException erro) {
        return ResponseEntity.status(erro.getStatusCode()).body(Map.of("erro",
                erro.getReason() == null ? "Não foi possível concluir a solicitação." : erro.getReason()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> dadosInvalidos(MethodArgumentNotValidException erro) {
        return ResponseEntity.badRequest().body(Map.of("erro", "Confira os campos obrigatórios e os limites de texto do agente."));
    }
}
