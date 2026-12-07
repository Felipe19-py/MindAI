package br.com.tcc.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller da página inicial.
 *
 * @Controller → devolve nomes de templates HTML (diferente de @RestController
 * que devolve JSON). O Spring Boot + Thymeleaf busca o template em
 * src/main/resources/templates/{nome}.html
 */
@Controller
public class HomeController {

    // GET /  →  renderiza templates/index.html
    @GetMapping("/")
    public String home() {
        return "index";
    }

    @GetMapping("/agente")
    public String agente() {
        return "agente";
    }

    @GetMapping("/setores")
    public String setores() {
        return "index";
    }

    // Atalhos diretos para cada setor
    @GetMapping("/rh")
    public String rh() {
        return "rh/chat";
    }

    @GetMapping("/ti")
    public String ti() {
        return "ti/chat";
    }

    @GetMapping("/financeiro")
    public String financeiro() {
        return "financeiro/chat";
    }
}
