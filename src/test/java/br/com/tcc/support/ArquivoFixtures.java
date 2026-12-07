package br.com.tcc.support;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

public final class ArquivoFixtures {
    private ArquivoFixtures() {}

    public static MockMultipartFile documento(String extensao) throws IOException {
        return switch (extensao) {
            case "pdf" -> pdf(true, false);
            case "xls", "xlsx" -> planilha(extensao, true);
            case "docx" -> word();
            default -> throw new IllegalArgumentException("Extensão de teste desconhecida.");
        };
    }

    public static MockMultipartFile pdf(boolean comTexto, boolean protegido) throws IOException {
        try (PDDocument documento = new PDDocument(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            PDPage pagina = new PDPage();
            documento.addPage(pagina);
            if (comTexto) {
                try (PDPageContentStream conteudo = new PDPageContentStream(documento, pagina)) {
                    conteudo.beginText();
                    conteudo.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    conteudo.newLineAtOffset(50, 700);
                    conteudo.showText("Regulamento: atendimento das 9h às 18h.");
                    conteudo.endText();
                }
            }
            if (protegido) {
                documento.protect(new StandardProtectionPolicy("senha-proprietario-teste", "senha-leitor-teste", new AccessPermission()));
            }
            documento.save(saida);
            return new MockMultipartFile("arquivo", "regulamento.pdf", "application/pdf", saida.toByteArray());
        }
    }

    public static MockMultipartFile planilha(String extensao, boolean preenchida) throws IOException {
        try (Workbook documento = extensao.equals("xls") ? new HSSFWorkbook() : new XSSFWorkbook();
             ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            Sheet resumo = documento.createSheet("Resumo");
            if (preenchida) {
                Row titulos = resumo.createRow(0);
                titulos.createCell(0).setCellValue("Item");
                titulos.createCell(2).setCellValue("Valor");
                Row receita = resumo.createRow(1);
                receita.createCell(0).setCellValue("Receita");
                receita.createCell(1).setCellValue(1234.5);
                CellStyle moeda = documento.createCellStyle();
                moeda.setDataFormat(documento.createDataFormat().getFormat("#,##0.00"));
                receita.getCell(1).setCellStyle(moeda);
                receita.createCell(2).setCellFormula("B2*2");
                receita.getCell(2).setCellStyle(moeda);
                documento.getCreationHelper().createFormulaEvaluator().evaluateAll();
                Sheet equipe = documento.createSheet("Equipe");
                Row pessoa = equipe.createRow(0);
                pessoa.createCell(0).setCellValue("Ana");
                pessoa.createCell(1).setCellValue("Suporte");
            }
            documento.write(saida);
            return new MockMultipartFile("arquivo", "dados." + extensao, "application/octet-stream", saida.toByteArray());
        }
    }

    public static MockMultipartFile word() throws IOException {
        try (XWPFDocument documento = new XWPFDocument(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            documento.createParagraph().createRun().setText("Procedimento de atendimento");
            XWPFTable tabela = documento.createTable(1, 2);
            tabela.getRow(0).getCell(0).setText("Horário");
            tabela.getRow(0).getCell(1).setText("Das 9h às 18h");
            documento.write(saida);
            return new MockMultipartFile("arquivo", "procedimento.docx", "application/octet-stream", saida.toByteArray());
        }
    }
}
