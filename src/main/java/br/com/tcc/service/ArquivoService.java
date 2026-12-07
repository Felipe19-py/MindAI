package br.com.tcc.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Service
public class ArquivoService {
    public static final int LIMITE_BYTES = 5 * 1024 * 1024;
    public static final int LIMITE_CARACTERES = 30_000;
    private static final Set<String> EXTENSOES = Set.of("pdf", "xlsx", "xls", "docx", "txt", "csv", "tsv", "md", "json");

    public String extrairTexto(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ArquivoInvalidoException("Selecione um arquivo que não esteja vazio.");
        }
        if (arquivo.getSize() > LIMITE_BYTES) {
            throw new ArquivoInvalidoException("O limite é de 5 MB por arquivo.");
        }
        String nome = arquivo.getOriginalFilename();
        int ponto = nome == null ? -1 : nome.lastIndexOf('.');
        String extensao = ponto < 0 ? "" : nome.substring(ponto + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSOES.contains(extensao)) {
            throw new ArquivoInvalidoException("Formato não aceito. Envie PDF, XLSX, XLS, DOCX, TXT, CSV, TSV, MD ou JSON.");
        }

        try (InputStream entrada = arquivo.getInputStream()) {
            byte[] dados = entrada.readNBytes(LIMITE_BYTES + 1);
            if (dados.length > LIMITE_BYTES) {
                throw new ArquivoInvalidoException("O limite é de 5 MB por arquivo.");
            }
            TextoLimitado texto = new TextoLimitado();
            switch (extensao) {
                case "pdf" -> lerPdf(dados, texto);
                case "xlsx", "xls" -> lerPlanilha(dados, texto);
                case "docx" -> lerWord(dados, texto);
                default -> texto.write(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(dados)).toString());
            }
            String conteudo = texto.toString().replace("\uFEFF", "").strip();
            if (conteudo.isBlank()) {
                String mensagem = extensao.equals("pdf")
                        ? "O PDF não contém texto extraível. PDFs digitalizados precisam passar por OCR antes do envio."
                        : "O arquivo não contém texto ou células preenchidas para análise.";
                throw new ArquivoInvalidoException(mensagem);
            }
            if (conteudo.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')) {
                throw new ArquivoInvalidoException("O arquivo contém dados binários ou caracteres inválidos. Exporte o texto em UTF-8.");
            }
            return conteudo;
        } catch (ArquivoInvalidoException e) {
            throw e;
        } catch (InvalidPasswordException | EncryptedDocumentException e) {
            throw new ArquivoInvalidoException("O arquivo está protegido por senha. Envie uma cópia sem senha.");
        } catch (CharacterCodingException e) {
            throw new ArquivoInvalidoException("Não foi possível ler o texto. Salve TXT, CSV, TSV, MD e JSON em UTF-8.");
        } catch (IOException | RuntimeException e) {
            throw new ArquivoInvalidoException("Não foi possível ler o arquivo. Confira se ele está íntegro e corresponde ao formato informado.");
        }
    }

    private void lerPdf(byte[] dados, TextoLimitado texto) throws IOException {
        try (PDDocument documento = Loader.loadPDF(dados)) {
            if (!documento.getCurrentAccessPermission().canExtractContent()) {
                throw new ArquivoInvalidoException("O PDF está protegido contra extração de texto. Envie uma cópia com permissão de leitura.");
            }
            PDFTextStripper extrator = new PDFTextStripper();
            extrator.setSortByPosition(true);
            extrator.writeText(documento, texto);
        }
    }

    private void lerPlanilha(byte[] dados, TextoLimitado texto) throws IOException {
        try (Workbook planilha = WorkbookFactory.create(new ByteArrayInputStream(dados))) {
            DataFormatter formato = new DataFormatter(Locale.forLanguageTag("pt-BR"));
            // Usa os valores salvos no Excel, sem recalcular fórmulas ou consultar vínculos externos.
            formato.setUseCachedValuesForFormulaCells(true);
            for (Sheet aba : planilha) {
                boolean cabecalhoEscrito = false;
                for (Row linha : aba) {
                    TextoLimitado valores = new TextoLimitado();
                    boolean preenchida = false;
                    for (int coluna = 0; coluna < linha.getLastCellNum(); coluna++) {
                        if (coluna > 0) valores.write('\t');
                        Cell celula = linha.getCell(coluna);
                        String valor = formato.formatCellValue(celula);
                        if (!valor.isBlank()) preenchida = true;
                        valores.write(valor);
                    }
                    if (preenchida) {
                        if (!cabecalhoEscrito) {
                            texto.write("Planilha: " + aba.getSheetName() + "\n");
                            cabecalhoEscrito = true;
                        }
                        texto.write(valores.toString());
                        texto.write('\n');
                    }
                }
            }
        }
    }

    private void lerWord(byte[] dados, TextoLimitado texto) throws IOException {
        try (XWPFDocument documento = new XWPFDocument(new ByteArrayInputStream(dados));
             XWPFWordExtractor extrator = new XWPFWordExtractor(documento)) {
            texto.write(extrator.getText());
        }
    }

    private static class TextoLimitado extends Writer {
        private final StringBuilder conteudo = new StringBuilder();

        @Override
        public void write(char[] caracteres, int inicio, int tamanho) {
            if (conteudo.length() + tamanho > LIMITE_CARACTERES) {
                throw new ArquivoInvalidoException("O texto extraído ultrapassa 30 mil caracteres. Divida o documento em arquivos menores.");
            }
            conteudo.append(caracteres, inicio, tamanho);
        }

        @Override
        public void flush() {}

        @Override
        public void close() {}

        @Override
        public String toString() {
            return conteudo.toString();
        }
    }
}
