package br.com.tcc.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

/**
 * DTO = Data Transfer Object
 * Objetos simples usados para trafegar dados entre
 * o frontend (JSON) e o backend (Java).
 * Não são entidades do banco — não têm @Entity.
 */
public class Dtos {

    // ── Requisição de chat ──────────────────────────────────
    /**
     * O que o frontend envia quando o usuário manda uma mensagem.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatRequest {
        private String mensagem;   // texto digitado pelo usuário
        private String setor;      // RH, TI ou FINANCEIRO
        private String dadosExtra; // conteúdo de arquivo colado (opcional)
    }

    // ── Resposta de chat ────────────────────────────────────
    /**
     * O que o backend devolve após processar com a IA.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatResponse {
        private String resposta;      // texto da IA
        private String tipoResposta;  // TEXTO, GRAFICO, TICKET
        private Object dadosGrafico;  // JSON para Chart.js (se houver)
        private boolean sucesso;
        private String erro;

        // Construtor para resposta simples de texto
        public static ChatResponse texto(String resposta) {
            return new ChatResponse(resposta, "TEXTO", null, true, null);
        }

        // Construtor para resposta com gráfico
        public static ChatResponse comGrafico(String resposta, Object dados) {
            return new ChatResponse(resposta, "GRAFICO", dados, true, null);
        }

        // Construtor para erro
        public static ChatResponse erro(String mensagem) {
            return new ChatResponse(null, "ERRO", null, false, mensagem);
        }
    }

    // ── Dados de gráfico para Chart.js ──────────────────────
    /**
     * Estrutura que o Chart.js espera para desenhar um gráfico.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DadosGrafico {
        private String tipo;       // bar, line, pie, doughnut
        private String titulo;
        private String[] labels;   // eixo X ou fatias
        private double[] valores;  // eixo Y ou tamanho das fatias
        private String[] cores;    // cores de cada barra/fatia
    }

    // ── Requisição de ticket ────────────────────────────────
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TicketRequest {
        private String titulo;
        private String descricao;
        private String solicitante;
    }
}
