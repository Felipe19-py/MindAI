package br.com.tcc.controller;

import br.com.tcc.service.agente.AcessoAgente;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.web.bind.annotation.*;
import java.io.*;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class RelatorioController {
    private final AcessoAgente acesso;
    public record Relatorio(@NotBlank @Size(max=150) String titulo,@NotBlank @Size(max=60000) String texto) {}

    @PostMapping("/api/exportar/{formato:docx|xlsx}")
    public void exportar(@PathVariable String formato, @Valid @RequestBody Relatorio r,
                          HttpServletRequest req,HttpServletResponse res) throws IOException {
        acesso.validarRequisicao(req);
        boolean excel=formato.equals("xlsx");
        res.setContentType("application/vnd.openxmlformats-officedocument."+
                (excel ? "spreadsheetml.sheet" : "wordprocessingml.document"));
        res.setHeader("Content-Disposition","attachment; filename=MindAI."+formato);
        res.setHeader("Cache-Control","no-store");
        var texto=r.texto().replaceAll("[\\p{Cntrl}&&[^\n\r\t]]","");
        if(excel) {
            try(var livro=new XSSFWorkbook()) {
                var aba=livro.createSheet("MindAI");
                aba.createFreezePane(0,1);
                aba.createRow(0).createCell(0).setCellValue(r.titulo());
                int i=1;
                for(String linha:texto.split("\\R")) {
                    var row=aba.createRow(i++);
                    String[] partes=linha.split("\\s+\\|\\s+",16);
                    for(int j=0;j<partes.length;j++) {
                        aba.setColumnWidth(j,(j==0?55:23)*256);
                        var c=row.createCell(j);
                        if(j>0 && partes[j].matches("-?\\d{1,14}\\.\\d{2}"))
                            c.setCellValue(Double.parseDouble(partes[j]));
                        else c.setCellValue(partes[j].substring(0,Math.min(32767,partes[j].length())));
                    }
                }
                livro.write(res.getOutputStream());
            }
        } else {
            try(var doc=new XWPFDocument()) {
                var cab=doc.createParagraph().createRun();
                cab.setColor("155E57");cab.setBold(true);cab.setFontSize(18);
                cab.setText("MindAI   /   "+r.titulo());
                for(String linha:texto.split("\\R")) {
                    var run=doc.createParagraph().createRun();
                    run.setFontSize(11);run.setText(linha);
                }
                doc.write(res.getOutputStream());
            }
        }
    }
}
