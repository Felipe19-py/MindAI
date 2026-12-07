package br.com.tcc.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * Armazena cada mensagem trocada entre usuário e IA.
 * Permite exibir o histórico da conversa na tela.
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "historico_chat")
public class HistoricoChat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Setor: RH, TI, FINANCEIRO
    private String setor;

    // USUARIO ou IA
    private String remetente;

    @Column(length = 5000)
    private String mensagem;

    private LocalDateTime dataHora;

    @PrePersist
    public void prePersist() {
        this.dataHora = LocalDateTime.now();
    }

    // Construtor conveniente para criar mensagens rapidamente
    public HistoricoChat(String setor, String remetente, String mensagem) {
        this.setor = setor;
        this.remetente = remetente;
        this.mensagem = mensagem;
    }
}
