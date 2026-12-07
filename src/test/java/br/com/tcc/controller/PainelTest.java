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
        "spring.datasource.url=jdbc:h2:mem:demo-tests;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.show-sql=false"})
@AutoConfigureMockMvc
class PainelTest {
@Autowired MockMvc mvc;
@Autowired ObjectMapper mapper;
@MockBean ChatLanguageModel model;
void enviar(String url,Map<String,String> body,String saida) throws Exception{
when(model.generate(anyList())).thenReturn(Response.from(AiMessage.from(saida)));
var res=mvc.perform(post("/api/"+url).cookie(dono).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body))).andExpect(status().isOk()).andExpect(jsonPath("$.sucesso").value(true));
if(url.contains("grafico"))res.andExpect(jsonPath("$.dadosGrafico.valores[1]").value(200.0));
else if(url.equals("chat"))res.andExpect(jsonPath("$.resposta").value(saida));
}
@Test void telas() throws Exception{for(String p:List.of("/","/setores","/agentes","/agente","/rh","/ti","/financeiro","/api/status"))mvc.perform(get(p)).andExpect(status().isOk());}
@Test void chats() throws Exception{for(String s:List.of("RH","TI","FINANCEIRO"))enviar("chat",Map.of("setor",s,"mensagem","Teste"),"Resposta "+s);}
@Test void grafico() throws Exception{enviar("financeiro/grafico",Map.of("mensagem","Jan 100 Fev 200"),"""
{"tipo":"bar","titulo":"Teste","labels":["Jan","Fev"],"valores":[100,200],"analise":"Crescimento"}
""");}
@Test void ticket() throws Exception{enviar("ti/ticket",Map.of("titulo","Impressora","descricao","Falha de teste","solicitante","Teste"),"""
{"categoria":"HARDWARE","prioridade":"MEDIA","sugestao":"Verificar"}
""");mvc.perform(get("/api/ti/tickets").cookie(dono)).andExpect(status().isOk()).andExpect(jsonPath("$[0].titulo").value("Impressora"));mvc.perform(get("/api/ti/tickets")).andExpect(jsonPath("$").isEmpty());}

private final Cookie dono = new Cookie("mindai_acesso","a".repeat(43));
private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder pedido(String rota,Object dados) throws Exception {
    return post("/api/painel/"+rota).cookie(dono).header("X-MindAI-Request","true")
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(dados));
}
@Test void ciclo() throws Exception {
    var res=mvc.perform(pedido("habilidade",Map.of("nome","Vendas","tarefa","financeiro","regras","")))
        .andExpect(status().isOk()).andReturn();
    String id=mapper.readTree(res.getResponse().getContentAsByteArray()).get("id").asText();
    var dados=Map.of("id",id,"texto","Mês;Receita;Despesa\nJan;1.250,50;250,50\nFev;500;700");
    mvc.perform(pedido("executar",dados)).andExpect(status().isOk())
        .andExpect(jsonPath("$.balanco.saldo").value(800.0)).andExpect(jsonPath("$.balanco.margem").value(45.70));
    mvc.perform(get("/api/painel").cookie(dono)).andExpect(jsonPath("$.total").value(1));
    mvc.perform(get("/api/painel")).andExpect(jsonPath("$.habilidades").isEmpty()).andExpect(jsonPath("$.total").value(0));
    mvc.perform(post("/api/painel/executar").header("X-MindAI-Request","true").contentType("application/json")
        .content(mapper.writeValueAsBytes(dados))).andExpect(status().isNotFound());
    mvc.perform(post("/api/painel/executar").contentType("application/json").content(mapper.writeValueAsBytes(dados)))
        .andExpect(status().isForbidden());
}
@Test void invalido() throws Exception {
    for(String s:List.of("Mes,Receita,Despesa\nJan,x,1","Mes,Receita,Despesa,Lucro\nJan,3,2,4"))
        mvc.perform(pedido("executar",Map.of("texto",s))).andExpect(status().isBadRequest());
}
@Test void perfilETarefa() throws Exception {
    mvc.perform(pedido("empresa",Map.of("perfil","Loja Azul"))).andExpect(status().isOk());
    mvc.perform(get("/api/painel")).andExpect(jsonPath("$.perfil").value(""));
    when(model.generate(anyList())).thenReturn(Response.from(AiMessage.from("OK")));
    var res=mvc.perform(pedido("habilidade",Map.of("nome","Ata","tarefa","tarefas","regras","")))
        .andExpect(status().isOk()).andReturn();
    String id=mapper.readTree(res.getResponse().getContentAsByteArray()).get("id").asText();
    mvc.perform(pedido("executar",Map.of("id",id,"texto","Reunião"))).andExpect(jsonPath("$.texto").value("OK"));
    verify(model).generate(org.mockito.ArgumentMatchers.<List<ChatMessage>>argThat(x->x.toString().contains("Loja Azul")));
}
@Test void exportacoes() throws Exception {
    for(String tipo:List.of("xlsx","docx")) {
        byte[] bytes=mvc.perform(post("/api/exportar/"+tipo).header("X-MindAI-Request","true")
                .contentType("application/json").content(mapper.writeValueAsBytes(Map.of("titulo","Teste","texto","Jan  |  25.30"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try(var in=new java.io.ByteArrayInputStream(bytes)) {
            if(tipo.equals("xlsx")) {
                try(var livro=new org.apache.poi.xssf.usermodel.XSSFWorkbook(in)){
                    assertThat(livro.getSheetAt(0).getRow(1).getCell(1).getNumericCellValue()).isEqualTo(25.3);
                }
            } else try(var doc=new org.apache.poi.xwpf.usermodel.XWPFDocument(in)){
                assertThat(doc.getParagraphs().get(1).getText()).contains("Jan");
            }
        }
    }
}
}
