package br.com.tcc.model;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "mensagem_agente")
public class MensagemAgente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private UUID agenteId;
    @Column(nullable = false, length = 10)
    private String remetente;
    @Lob
    @Column(nullable = false)
    private String conteudo;
    @Lob
    private String contextoArquivo;
    @Column(nullable = false)
    private LocalDateTime criadoEm;

    public MensagemAgente(UUID agenteId, String remetente, String conteudo, String contextoArquivo) {
        this.agenteId = agenteId;
        this.remetente = remetente;
        this.conteudo = conteudo;
        this.contextoArquivo = contextoArquivo;
    }

    @PrePersist
    void registrarCriacao() {
        criadoEm = LocalDateTime.now();
    }
}
