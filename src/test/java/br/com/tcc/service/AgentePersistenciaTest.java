package br.com.tcc.service;

import br.com.tcc.TccApplication;
import br.com.tcc.dto.AgenteDtos.CriarAgente;
import br.com.tcc.model.MensagemAgente;
import br.com.tcc.service.agente.AgenteService;
import br.com.tcc.service.agente.MensagemAgenteRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgentePersistenciaTest {
    @TempDir Path pasta;

    @Test
    void agenteEHistoricoContinuamAposFecharEReabrirAplicacao() {
        String conexao = "jdbc:h2:file:" + pasta.resolve("banco").toString().replace('\\', '/') + ";DB_CLOSE_ON_EXIT=FALSE";
        String proprietario = "a".repeat(64);
        UUID id;
        try (ConfigurableApplicationContext primeira = iniciar(conexao)) {
            id = primeira.getBean(AgenteService.class).criar(proprietario, new CriarAgente(
                    "Atendimento persistente", "Loja", "Comércio", "Clientes locais", "Responder dúvidas", "Objetivo",
                    "Pedidos em dois dias.", "Consulte as regras e peça esclarecimentos quando necessário.")).id();
            primeira.getBean(MensagemAgenteRepository.class).saveAll(List.of(
                    new MensagemAgente(id, "USUARIO", "Qual é o prazo?", null),
                    new MensagemAgente(id, "IA", "O prazo é de dois dias.", null)));
        }
        try (ConfigurableApplicationContext segunda = iniciar(conexao)) {
            AgenteService agentes = segunda.getBean(AgenteService.class);
            assertThat(agentes.obter(id, proprietario).nome()).isEqualTo("Atendimento persistente");
            assertThat(agentes.listar(proprietario)).hasSize(1);
            assertThat(agentes.historico(id, proprietario)).extracting(m -> m.conteudo())
                    .containsExactly("Qual é o prazo?", "O prazo é de dois dias.");
            assertThat(segunda.getBean(Flyway.class).info().applied()).hasSize(3);
            assertThatThrownBy(() -> agentes.obter(id, "b".repeat(64)))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        }
    }

    private ConfigurableApplicationContext iniciar(String conexao) {
        return new SpringApplicationBuilder(TccApplication.class).web(WebApplicationType.NONE).run(
                "--spring.config.import=", "--gemini.api.key=chave-local-de-teste", "--spring.datasource.url=" + conexao,
                "--spring.jpa.show-sql=false", "--spring.main.banner-mode=off", "--logging.level.root=WARN");
    }
}
