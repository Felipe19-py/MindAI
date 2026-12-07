package br.com.tcc.controller;

import br.com.tcc.dto.Dtos.ChatResponse;
import br.com.tcc.service.financeiro.FinanceiroService;
import br.com.tcc.service.rh.RhService;
import br.com.tcc.service.ti.TiService;
import br.com.tcc.support.ArquivoFixtures;
import dev.langchain4j.model.chat.ChatLanguageModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.config.import=", "gemini.api.key=chave-local-de-teste",
        "spring.datasource.url=jdbc:h2:mem:arquivos-tests;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"})
@AutoConfigureMockMvc
class ArquivoControllerTest {
    @Autowired private MockMvc mvc;
    @MockBean private ChatLanguageModel model;
    @MockBean private RhService rh;
    @MockBean private TiService ti;
    @MockBean private FinanceiroService financeiro;

    @BeforeEach
    void prepararRespostas() {
        when(rh.processar(anyString(), anyString())).thenReturn(ChatResponse.texto("Análise RH"));
        when(ti.processar(anyString(), anyString())).thenReturn(ChatResponse.texto("Análise TI"));
        when(financeiro.processar(anyString(), anyString())).thenReturn(ChatResponse.texto("Análise financeira"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RH", "TI", "FINANCEIRO"})
    void enviaTextoExtraidoEInstrucaoAoChatCorreto(String setor) throws Exception {
        mvc.perform(multipart("/api/upload/" + setor).file(ArquivoFixtures.documento("pdf")).param("instrucao", "Resuma as regras"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sucesso").value(true));
        switch (setor) {
            case "RH" -> verify(rh).processar(eq("Resuma as regras"), contains("Regulamento"));
            case "TI" -> verify(ti).processar(eq("Resuma as regras"), contains("Regulamento"));
            default -> verify(financeiro).processar(eq("Resuma as regras"), contains("Regulamento"));
        }
        verifyNoInteractions(model);
    }

    @ParameterizedTest
    @ValueSource(strings = {"pdf", "xlsx", "xls", "docx"})
    void disponibilizaDocumentosNaCriacaoDoAgenteSemChamarIa(String extensao) throws Exception {
        mvc.perform(multipart("/api/agente/arquivo").file(ArquivoFixtures.documento(extensao)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.texto").isNotEmpty());
        verifyNoInteractions(model, rh, ti, financeiro);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/upload/RH", "/api/upload/TI", "/api/upload/FINANCEIRO", "/api/agente/arquivo"})
    void retornaErroUtilERecusaArquivoInvalidoAntesDeConsultarIa(String rota) throws Exception {
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "invalido.pdf", "application/pdf", "arquivo corrompido".getBytes());
        mvc.perform(multipart(rota).file(arquivo))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.sucesso").value(false))
                .andExpect(jsonPath("$.erro", containsString("Não foi possível ler o arquivo")));
        verifyNoInteractions(model, rh, ti, financeiro);
    }

    @Test
    void rejeitaSetorInvalidoAntesDeProcessarDocumento() throws Exception {
        mvc.perform(multipart("/api/upload/INVALIDO").file(ArquivoFixtures.documento("pdf")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").value("Setor inválido."));
        verifyNoInteractions(model, rh, ti, financeiro);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/rh", "/ti", "/financeiro", "/agente"})
    void paginasOferecemOsNovosFormatosDeAnexo(String rota) throws Exception {
        mvc.perform(get(rota)).andExpect(status().isOk())
                .andExpect(content().string(containsString("accept=\".pdf,.xlsx,.xls,.docx,.txt,.csv,.tsv,.md,.json\"")))
                .andExpect(content().string(containsString("5 MB")));
    }
}
