package br.com.tcc.controller;

import br.com.tcc.service.agente.AcessoAgente;
import br.com.tcc.service.agente.AgenteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@Controller
@RequiredArgsConstructor
public class AgentesPageController {
    private final AgenteService agentes;
    private final AcessoAgente acesso;

    @GetMapping("/agentes")
    public String listar(Model pagina, HttpServletRequest requisicao, HttpServletResponse resposta) {
        pagina.addAttribute("agentes", agentes.listar(acesso.proprietario(requisicao, resposta)));
        return "agentes/lista";
    }

    @GetMapping("/agentes/{id}")
    public String chat(@PathVariable UUID id, Model pagina, HttpServletRequest requisicao, HttpServletResponse resposta) {
        String proprietario = acesso.proprietario(requisicao, resposta);
        pagina.addAttribute("agente", agentes.obter(id, proprietario));
        pagina.addAttribute("mensagens", agentes.historico(id, proprietario));
        return "agentes/chat";
    }
}
