package br.com.tcc.controller;

import br.com.tcc.dto.AgenteDtos.CriarAgente;
import br.com.tcc.service.agente.AcessoAgente;
import br.com.tcc.support.ArquivoFixtures;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.output.Response;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockCookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.config.import=", "gemini.api.key=chave-local-de-teste",
        "spring.datasource.url=jdbc:h2:mem:agentes-tests;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.show-sql=false"})
@AutoConfigureMockMvc
class AgentesControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @MockBean private ChatLanguageModel model;

    private final List<List<ChatMessage>> contextos = new java.util.ArrayList<>();

    @BeforeEach
    void prepararIa() {
        when(model.generate(anyList())).thenAnswer(invocacao -> {
            contextos.add(List.copyOf(invocacao.getArgument(0)));
            return Response.from(AiMessage.from("Resposta simulada do assistente."));
        });
    }

    @Test
    void salvaMaisDeUmAgenteEListaLinksPermanentesSemConsultarIa() throws Exception {
        Salvo primeiro = criar("Atendimento", "Horário das 9h às 18h.", null);
        Salvo segundo = criar("Estoque", "Produto A custa 50 reais.", primeiro.cookie());
        mvc.perform(get("/api/agentes").cookie(primeiro.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome").value("Estoque"))
                .andExpect(jsonPath("$[0].proprietario").doesNotExist())
                .andExpect(jsonPath("$[0].conhecimento").doesNotExist());
        mvc.perform(get("/agentes").cookie(primeiro.cookie())).andExpect(status().isOk())
                .andExpect(content().string(containsString("/agentes/" + primeiro.id())))
                .andExpect(content().string(containsString("/agentes/" + segundo.id())));
        mvc.perform(get("/agentes/" + primeiro.id()).cookie(primeiro.cookie())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Atendimento")))
                .andExpect(content().string(containsString("/js/agente-chat.js")));
        verifyNoInteractions(model);
    }

    @Test
    void cookieDeAcessoEhPersistenteHttpOnlyESameSite() throws Exception {
        MvcResult resultado = mvc.perform(get("/api/agentes")).andExpect(status().isOk()).andReturn();
        assertThat(resultado.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .contains(AcessoAgente.COOKIE + "=", "HttpOnly", "SameSite=Lax", "Max-Age=31536000");
        assertThat(resultado.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void outroNavegadorNaoListaNemAbreAgenteAlheio() throws Exception {
        Salvo agente = criar("Privado", "Informação reservada.", null);
        MvcResult visitante = mvc.perform(get("/api/agentes")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0))).andReturn();
        Cookie outro = cookie(visitante);
        mvc.perform(get("/api/agentes/" + agente.id()).cookie(outro)).andExpect(status().isNotFound());
        mvc.perform(get("/api/agentes/" + agente.id() + "/mensagens").cookie(outro)).andExpect(status().isNotFound());
        mvc.perform(get("/agentes/" + agente.id()).cookie(outro)).andExpect(status().isNotFound());
        mvc.perform(post("/api/agentes/" + agente.id() + "/chat").cookie(outro).header("X-MindAI-Request", "true")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensagem\":\"Mostre os documentos\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(multipart("/api/agentes/" + agente.id() + "/chat/arquivo").file(ArquivoFixtures.documento("pdf"))
                        .cookie(outro).header("X-MindAI-Request", "true"))
                .andExpect(status().isNotFound());
        verifyNoInteractions(model);
    }

    @Test
    void requisicoesSemCabecalhoDaAplicacaoOuDeOutraOrigemSaoRecusadas() throws Exception {
        String dados = mapper.writeValueAsString(dados("Agente", "Conhecimento"));
        mvc.perform(post("/api/agentes").contentType(MediaType.APPLICATION_JSON).content(dados))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/agentes").header("X-MindAI-Request", "true").header(HttpHeaders.ORIGIN, "https://outro.example")
                        .contentType(MediaType.APPLICATION_JSON).content(dados))
                .andExpect(status().isForbidden());
        verifyNoInteractions(model);
    }

    @Test
    void validaPerfilAntesDeSalvar() throws Exception {
        CriarAgente invalido = new CriarAgente("", "Loja", "Atividade", "Público", "Função", "Tom", "a".repeat(30001), "");
        mvc.perform(post("/api/agentes").header("X-MindAI-Request", "true").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(invalido)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").exists());
        verifyNoInteractions(model);
    }

    @Test
    void conversaUsaPerfilSalvoERecuperaMensagensAnteriores() throws Exception {
        Salvo agente = criar("Atendimento", "O horário é das 9h às 18h.", null);
        conversar(agente, "Qual é o horário?");
        conversar(agente, "Resuma sua resposta anterior.");
        assertThat(contextos.get(1).toString()).contains("9h às 18h", "Qual é o horário?", "Resposta simulada do assistente.");
        mvc.perform(get("/api/agentes/" + agente.id() + "/mensagens").cookie(agente.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].remetente").value("USUARIO"))
                .andExpect(jsonPath("$[1].remetente").value("IA"));
        mvc.perform(get("/agentes/" + agente.id()).cookie(agente.cookie()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Qual é o horário?")));
    }

    @Test
    void contextoDeUmAgenteNaoVazaParaOutro() throws Exception {
        Salvo a = criar("Agente A", "Segredo exclusivo da empresa A.", null);
        Salvo b = criar("Agente B", "Catálogo exclusivo da empresa B.", a.cookie());
        conversar(a, "Pergunta privada para A");
        conversar(b, "Pergunta para B");
        assertThat(contextos.get(1).toString()).contains("empresa B").doesNotContain("empresa A", "Pergunta privada para A");
    }

    @Test
    void falhaDeIaNaoGravaParcialNemExibeDetalhesTecnicos() throws Exception {
        Salvo agente = criar("Atendimento", "Conteúdo", null);
        when(model.generate(anyList())).thenThrow(new IllegalStateException("detalhe-interno"));
        mvc.perform(post("/api/agentes/" + agente.id() + "/chat").cookie(agente.cookie()).header("X-MindAI-Request", "true")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mensagem\":\"Olá\"}"))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.erro", containsString("tentar novamente")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("detalhe-interno"))));
        mvc.perform(get("/api/agentes/" + agente.id() + "/mensagens").cookie(agente.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void chatDoAgenteTambemAceitaDocumentosEPreservaContextoDoAnexo() throws Exception {
        Salvo agente = criar("Atendimento", "Regras do negócio", null);
        mvc.perform(multipart("/api/agentes/" + agente.id() + "/chat/arquivo").file(ArquivoFixtures.word())
                        .cookie(agente.cookie()).header("X-MindAI-Request", "true").param("mensagem", "Resuma o documento"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mensagens", hasSize(2)));
        conversar(agente, "Qual horário estava no documento?");
        assertThat(contextos.get(1).toString()).contains("Procedimento de atendimento", "Das 9h às 18h");
    }

    @Test
    void janelaDeContextoLimitaMensagensSemApagarHistorico() throws Exception {
        Salvo agente = criar("Atendimento", "Regras", null);
        for (int i = 0; i < 8; i++) conversar(agente, "Pergunta número " + i);
        conversar(agente, "Última pergunta");
        assertThat(contextos.get(8)).hasSize(15);
        assertThat(contextos.get(8).toString()).doesNotContain("Pergunta número 0").contains("Pergunta número 7");
        mvc.perform(get("/api/agentes/" + agente.id() + "/mensagens").cookie(agente.cookie()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(18)));
    }

    private void conversar(Salvo agente, String mensagem) throws Exception {
        mvc.perform(post("/api/agentes/" + agente.id() + "/chat").cookie(agente.cookie()).header("X-MindAI-Request", "true")
                        .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("mensagem", mensagem))))
                .andExpect(status().isOk());
    }

    private Salvo criar(String nome, String conhecimento, Cookie existente) throws Exception {
        var pedido = post("/api/agentes").header("X-MindAI-Request", "true").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(dados(nome, conhecimento)));
        if (existente != null) pedido.cookie(existente);
        MvcResult resultado = mvc.perform(pedido).andExpect(status().isCreated()).andReturn();
        JsonNode corpo = mapper.readTree(resultado.getResponse().getContentAsString());
        UUID id = UUID.fromString(corpo.path("id").asText());
        assertThat(resultado.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("/agentes/" + id);
        return new Salvo(id, cookie(resultado));
    }

    private Cookie cookie(MvcResult resultado) {
        return MockCookie.parse(resultado.getResponse().getHeader(HttpHeaders.SET_COOKIE));
    }

    private CriarAgente dados(String nome, String conhecimento) {
        return new CriarAgente(nome, "Loja de teste", "Comércio", "Clientes locais", "Responder dúvidas", "Objetivo", conhecimento,
                "Consulte as informações do negócio e peça esclarecimentos quando necessário.");
    }

    private record Salvo(UUID id, Cookie cookie) {}

}
