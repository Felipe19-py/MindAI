package br.com.tcc.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * Entidade Ticket — representa um chamado do setor de TI.
 *
 * @Entity  → JPA vai criar uma tabela "ticket" no H2 automaticamente
 * @Data    → Lombok gera getters, setters, toString, equals (menos código)
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ticket")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // auto-incremento
    private Long id;

    @Column(nullable = false)
    private String titulo;
    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(length=64)
    private String proprietario;

    @Column(length = 2000)
    private String descricao;

    // Prioridade classificada pela IA: BAIXA, MEDIA, ALTA, CRITICA
    private String prioridade;

    // Categoria detectada pela IA: HARDWARE, SOFTWARE, REDE, ACESSO, OUTRO
    private String categoria;

    // Status atual do ticket
    private String status; // ABERTO, EM_ANDAMENTO, RESOLVIDO

    // Nome de quem abriu o ticket
    private String solicitante;

    // Sugestão de solução gerada pela IA
    @Column(length = 3000)
    private String sugestaoIA;

    // Data de criação — preenchida automaticamente
    private LocalDateTime dataCriacao;

    // Executado antes de salvar no banco
    @PrePersist
    public void prePersist() {
        this.dataCriacao = LocalDateTime.now();
        if (this.status == null) this.status = "ABERTO";
    }
}
