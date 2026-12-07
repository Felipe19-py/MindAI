package br.com.tcc.model;

import br.com.tcc.dto.AgenteDtos.CriarAgente;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "agente")
public class Agente {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, length = 64)
    private String proprietario;
    @Column(nullable = false, length = 120)
    private String nome;
    @Column(nullable = false, length = 120)
    private String loja;
    @Column(nullable = false, length = 500)
    private String atividade;
    @Column(nullable = false, length = 500)
    private String publico;
    @Column(nullable = false, length = 1000)
    private String funcao;
    @Column(nullable = false, length = 120)
    private String tom;
    @Lob
    @Column(nullable = false)
    private String conhecimento;
    @Column(nullable = false, length = 6000)
    private String instrucoes;
    @Column(nullable = false)
    private LocalDateTime criadoEm;

    public Agente(String proprietario, CriarAgente dados) {
        this.proprietario = proprietario;
        nome = dados.nome().strip();
        loja = dados.loja().strip();
        atividade = dados.atividade().strip();
        publico = dados.publico().strip();
        funcao = dados.funcao().strip();
        tom = dados.tom().strip();
        conhecimento = dados.conhecimento() == null ? "" : dados.conhecimento().strip();
        instrucoes = dados.instrucoes().strip();
    }

    @PrePersist
    void registrarCriacao() {
        criadoEm = LocalDateTime.now();
    }
}
