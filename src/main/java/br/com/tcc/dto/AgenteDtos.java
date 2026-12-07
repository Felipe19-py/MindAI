package br.com.tcc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public final class AgenteDtos {
    private AgenteDtos() {}

    public record CriarAgente(
            @NotBlank @Size(max = 120) String nome,
            @NotBlank @Size(max = 120) String loja,
            @NotBlank @Size(max = 500) String atividade,
            @NotBlank @Size(max = 500) String publico,
            @NotBlank @Size(max = 1000) String funcao,
            @NotBlank @Size(max = 120) String tom,
            @Size(max = 30000) String conhecimento,
            @NotBlank @Size(max = 6000) String instrucoes) {}

    public record ResumoAgente(UUID id, String nome, String loja, String funcao, LocalDateTime criadoEm) {}

    public record MensagemPedido(@NotBlank @Size(max = 2000) String mensagem) {}

    public record MensagemResposta(long id, String remetente, String conteudo, LocalDateTime criadoEm) {}
}
