package br.com.tcc.service;

import br.com.tcc.support.ArquivoFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ArquivoServiceTest {
    private final ArquivoService service = new ArquivoService();

    @ParameterizedTest
    @ValueSource(strings = {"txt", "csv", "tsv", "md", "json", "CSV"})
    void leTextoUtf8ComAcentosEBom(String extensao) {
        String conteudo = "Funcionário;Setor\nJoão;Financeiro";
        assertThat(service.extrairTexto(texto("dados." + extensao, "\uFEFF" + conteudo))).isEqualTo(conteudo);
    }

    @Test
    void extraiTextoDePdf() throws Exception {
        assertThat(service.extrairTexto(ArquivoFixtures.documento("pdf")))
                .contains("Regulamento: atendimento das 9h às 18h.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"xls", "xlsx"})
    void leTodasAsAbasPreservandoColunasValoresFormatadosEFormulasSalvas(String extensao) throws Exception {
        assertThat(service.extrairTexto(ArquivoFixtures.documento(extensao)))
                .contains("Planilha: Resumo", "Item\t\tValor", "Receita\t1.234,50\t2.469,00", "Planilha: Equipe", "Ana\tSuporte")
                .doesNotContain("B2*2");
    }

    @Test
    void extraiParagrafosETabelasDeWord() throws Exception {
        assertThat(service.extrairTexto(ArquivoFixtures.word()))
                .contains("Procedimento de atendimento", "Horário", "Das 9h às 18h");
    }

    @ParameterizedTest
    @ValueSource(strings = {"programa.exe", "foto.png", "arquivo.zip", "antigo.doc", "pdf"})
    void recusaFormatosNaoSuportados(String nome) {
        assertThatThrownBy(() -> service.extrairTexto(texto(nome, "conteudo")))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("Formato não aceito");
    }

    @ParameterizedTest
    @ValueSource(strings = {"pdf", "xls", "xlsx", "docx"})
    void recusaConteudoQueNaoCorrespondeAoDocumento(String extensao) {
        assertThatThrownBy(() -> service.extrairTexto(texto("falso." + extensao, "isto não é um documento binário")))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("Não foi possível ler o arquivo");
    }

    @Test
    void recusaArquivoVazio() {
        assertThatThrownBy(() -> service.extrairTexto(texto("vazio.txt", "")))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("vazio");
    }

    @Test
    void recusaPdfSemTextoComOrientacaoParaOcr() {
        assertThatThrownBy(() -> service.extrairTexto(ArquivoFixtures.pdf(false, false)))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("OCR");
    }

    @Test
    void recusaPdfProtegidoPorSenha() {
        assertThatThrownBy(() -> service.extrairTexto(ArquivoFixtures.pdf(true, true)))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("senha");
    }

    @Test
    void recusaPlanilhaSemDados() {
        assertThatThrownBy(() -> service.extrairTexto(ArquivoFixtures.planilha("xlsx", false)))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("células preenchidas");
    }

    @Test
    void recusaTextoComCodificacaoInvalida() {
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "texto.txt", "text/plain", new byte[]{(byte) 0xC3, 0x28});
        assertThatThrownBy(() -> service.extrairTexto(arquivo))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("UTF-8");
    }

    @Test
    void recusaDadosBinariosRenomeadosParaTexto() {
        assertThatThrownBy(() -> service.extrairTexto(texto("binario.txt", "teste\0binario")))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("dados binários");
    }

    @Test
    void recusaArquivoAcimaDeCincoMegabytes() {
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "grande.pdf", "application/pdf", new byte[5 * 1024 * 1024 + 1]);
        assertThatThrownBy(() -> service.extrairTexto(arquivo))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("5 MB");
    }

    @Test
    void recusaTextoAcimaDoLimiteSemTruncar() {
        assertThatThrownBy(() -> service.extrairTexto(texto("grande.txt", "a".repeat(30_001))))
                .isInstanceOf(ArquivoInvalidoException.class).hasMessageContaining("30 mil caracteres");
    }

    @Test
    void aceitaTextoNoLimiteDeCaracteres() {
        String conteudo = "a".repeat(30_000);
        assertThat(service.extrairTexto(texto("limite.txt", conteudo))).isEqualTo(conteudo);
    }

    private MockMultipartFile texto(String nome, String conteudo) {
        return new MockMultipartFile("arquivo", nome, "text/plain", conteudo.getBytes(StandardCharsets.UTF_8));
    }
}
