# MindAI

Sistema corporativo de inteligência artificial desenvolvido em **Java 17** como Trabalho de Conclusão de Curso em Ciência da Computação.

O MindAI foi projetado para apoiar pequenas empresas em tarefas administrativas recorrentes. A aplicação permite configurar assistentes por área, analisar documentos e transformar tarefas personalizadas em habilidades reutilizáveis, sem exigir conhecimentos de programação ou elaboração de prompts.

## Funcionalidades

- Dashboard com indicadores de agentes, habilidades, análises e chamados.
- Criação guiada de agentes personalizados, com histórico de conversas persistente.
- Criação de habilidades a partir de documentos e sugestões do Gemini.
- Perfil empresarial utilizado como contexto nas consultas.
- Assistentes especializados em RH, TI e Financeiro.
- Classificação de chamados de suporte e organização de tickets.
- Leitura de PDF, Word, Excel, CSV e arquivos de texto.
- Balanço financeiro calculado em Java com `BigDecimal`, disponível mesmo sem internet.
- Relatórios exportáveis em Word e Excel e opção de impressão em PDF.

## Arquitetura

```mermaid
flowchart TD
    U[Usuário] --> W[Thymeleaf e JavaScript]
    W --> C[Controllers Spring Boot]
    C --> S[Serviços Java]
    S --> H[(H2 / Flyway)]
    S --> G[LangChain4j / Google Gemini]
    S --> D[Apache POI / PDFBox]
```

| Tecnologia | Responsabilidade |
|---|---|
| Java 17 e Spring Boot | Backend, regras de negócio e API REST |
| H2, Spring Data JPA e Flyway | Persistência local e migrações |
| LangChain4j e Google Gemini | Assistência e interpretação de documentos |
| Thymeleaf, JavaScript e CSS | Interface web |
| Apache POI e PDFBox | Leitura e exportação de documentos |
| JUnit e MockMvc | Testes automatizados |

## Como executar

Pré-requisitos: JDK 17 e Maven 3.9 ou IntelliJ IDEA com suporte Maven.

1. Clone este repositório e abra a pasta que contém `pom.xml`.
2. Copie `.env.example` para `.env` e configure `GEMINI_API_KEY` com sua chave. Sem a chave, as funcionalidades locais continuam disponíveis.
3. Execute a classe `br.com.tcc.TccApplication` no IntelliJ, ou use:

```bash
mvn spring-boot:run
```

Sistema: [http://localhost:8080](http://localhost:8080).

Console H2: [http://localhost:8080/h2-console/](http://localhost:8080/h2-console/). Utilize o endereço JDBC exibido no console de inicialização, usuário `sa` e senha vazia. O banco é criado automaticamente no diretório `data/`.

## Demonstração

1. Abra Visão geral e clique em **Usar vendas fictícias**.
2. Salve a habilidade de fechamento mensal e clique em **Calcular agora**.
3. Confira os valores calculados em Java e exporte o relatório.
4. Envie uma ata fictícia, peça sugestões ao Gemini, revise e salve uma tarefa.
5. Reutilize a habilidade com outro documento e consulte o histórico.

Os dados fictícios do balanço de exemplo totalizam receita de R$ 548.000, custos de R$ 396.000, resultado de R$ 152.000 e margem de 27,74%.

Veja o [roteiro de apresentação](docs/APRESENTACAO.md) para mais detalhes.

## Testes

```bash
mvn test
```

A suíte valida criação e isolamento de agentes, anexos, persistência, cálculos financeiros, exportações, recuperação em falhas temporárias e habilidades. Chamadas ao Gemini são simuladas nos testes automatizados. A integração real foi validada separadamente com dados fictícios.

## Segurança e limitações

Este é um protótipo acadêmico de execução local. A identificação do espaço é feita por cookie; autenticação corporativa, permissões por função e implantação em produção ficam como possibilidades de evolução. O H2 não depende de um servidor externo. As funções de IA requerem conexão e disponibilidade do Gemini. Nenhuma chave de API ou base de dados de usuários é versionada.

## Projeto acadêmico

Desenvolvido no contexto do TCC de Ciência da Computação da Universidade Cruzeiro do Sul.
