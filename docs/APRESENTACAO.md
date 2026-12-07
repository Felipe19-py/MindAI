# MindAI — demonstração

Use o JDK 17 no IntelliJ, importe o pom.xml como projeto Maven e execute br.com.tcc.TccApplication. A aplicação roda em http://localhost:8080/ e o console H2 em http://localhost:8080/h2-console/.

O banco padrão é jdbc:h2:file:./data/tccdb, usuário sa e senha vazia. Abra o console pelo mesmo computador. O Flyway cria as tabelas e executa as migrações automaticamente. Mantenha os dados na pasta data durante reinicializações.

Copie .env.example para .env e preencha GEMINI_API_KEY com sua chave. Sem chave, o cálculo financeiro local e as funções de persistência continuam disponíveis. É possível configurar um segundo modelo compatível em GEMINI_FALLBACK_MODEL; se não for configurado, a segunda tentativa usa o modelo principal.

## Roteiro

1. Abra Visão geral e mostre os indicadores reais.
2. Clique em Usar vendas fictícias, salve a habilidade e calcule. Receita de R$ 548.000, custos de R$ 396.000, resultado de R$ 152.000 e margem de 27,74%.
3. Exporte o resultado em Excel ou Word. Imprimir / PDF abre a impressão do navegador para salvar PDF.
4. Cole uma ata fictícia e clique em Sugerir com Gemini. Escolha uma tarefa, revise as instruções, salve e execute.
5. Abra Minha empresa e salve informações fictícias. Essas referências são usadas nos agentes e nas habilidades com IA.
6. Navegue pelos setores e pelos agentes existentes. Abra o H2 para mostrar as tabelas habilidade, empresa, analise, agente, mensagem_agente e ticket.

A identificação é feita pelo cookie do navegador. É uma demonstração local, sem login nem níveis de acesso corporativo. Os chamados anteriores à migração V3 permanecem no banco, sem aparecer na lista por navegador até serem associados por um processo de migração autorizado. O gráfico financeiro local funciona sem biblioteca externa; o gráfico do Gemini usa Chart.js quando disponível e barras locais como alternativa.

Os dados de demonstração são fictícios. Consulte a disponibilidade e a cota do Gemini antes da banca.
