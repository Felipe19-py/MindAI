package br.com.tcc.service.financeiro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.*;

public record Balanco(List<Linha> linhas, BigDecimal receita, BigDecimal custos, BigDecimal saldo,
                      BigDecimal margem, boolean orcamento) {
    public record Linha(String periodo, BigDecimal entrada, BigDecimal saida, BigDecimal saldo) {}

    private static BigDecimal valor(String campo) {
        String s = campo.trim().replaceFirst("^R\\$\\s*", "");
        if (s.matches("-?\\d{1,3}(\\.\\d{3})+(,\\d{1,2})?")) s = s.replace(".", "");
        if (!s.matches("-?\\d{1,12}([.,]\\d{1,2})?")) throw new IllegalArgumentException();
        return new BigDecimal(s.replace(',', '.')).setScale(2);
    }

    public static Balanco calcular(String texto) {
        String[] dados = texto.strip().replaceFirst("^Planilha: [^\\r\\n]*\\R", "").split("\\R");
        String sep = dados[0].contains("\t") ? "\t" : dados[0].contains(";") ? ";" : ",";
        String cab = Normalizer.normalize(dados[0], Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        List<String> col = Arrays.stream(cab.split(sep,-1)).map(String::strip).toList();
        boolean orc = col.contains("orcamento");
        int ent = col.indexOf(orc ? "orcamento" : "receita");
        int sai = col.indexOf(orc ? "gasto real" : col.contains("despesas") ? "despesas" : "despesa");
        int cmv = col.indexOf("cmv");
        if (ent < 1 || sai < 1 || dados.length < 2 || dados.length > 501 ||
                new HashSet<>(col).size()!=col.size() || col.stream().skip(1).anyMatch(c ->
                !(orc ? Set.of("orcamento","gasto real") : Set.of("receita","despesa","despesas","cmv","lucro")).contains(c))
                || col.contains("despesa") && col.contains("despesas"))
            throw new IllegalArgumentException("Use até 500 linhas com Mês;Receita;Despesa ou Departamento;Orçamento;Gasto Real. Separe decimais com vírgula.");
        var linhas = new ArrayList<Linha>();
        BigDecimal entradas = BigDecimal.ZERO, saidas = BigDecimal.ZERO;
        for (int i=1; i<dados.length; i++) {
            String[] campos = dados[i].split(sep,-1);
            try {
                if (campos.length!=col.size() || campos[0].isBlank() || campos[0].length()>100)
                    throw new IllegalArgumentException();
                var a = valor(campos[ent]);
                var b = valor(campos[sai]).add(cmv<0 ? BigDecimal.ZERO : valor(campos[cmv]));
                var saldo = a.subtract(b);
                if (col.contains("lucro") && valor(campos[col.indexOf("lucro")]).compareTo(saldo)!=0)
                    throw new IllegalArgumentException();
                linhas.add(new Linha(campos[0].strip(),a,b,saldo));
                entradas = entradas.add(a);
                saidas = saidas.add(b);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Confira a linha " + (i+1) + ". Verifique os valores, as colunas e o lucro informado.");
            }
        }
        var total = entradas.subtract(saidas);
        return new Balanco(linhas,entradas,saidas,total,entradas.signum()==0 || orc ? null :
                total.movePointRight(2).divide(entradas,2,RoundingMode.HALF_UP),orc);
    }

    public String resumo() {
        var moeda = java.text.NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"));
        return (orcamento ? "Orçamento " : "Receita ") + moeda.format(receita)
                + (orcamento ? " • Gasto real " : " • Custos e despesas ") + moeda.format(custos)
                + (orcamento ? " • Saldo " : " • Resultado ") + moeda.format(saldo)
                + (orcamento ? "" : " • Margem " + (margem == null ? "indefinida" : margem.toPlainString().replace('.',',')+"%"));
    }
}
