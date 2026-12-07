'use strict';
const $ = id => document.getElementById(id);
const perguntas = [
    ['loja', 'Qual é o nome da sua loja ou negócio?', 'Se você trabalha por conta própria, pode usar seu nome.', 120],
    ['atividade', 'O que você vende ou oferece?', 'Exemplo: faço bolos por encomenda e doces para festas.', 500],
    ['publico', 'Quem você costuma atender?', 'Conte quem são seus clientes e o que eles procuram.', 500],
    ['funcao', 'Qual será a principal função do assistente?', 'Exemplo: tirar dúvidas sobre o cardápio e orientar como encomendar.', 1000],
    ['tom', 'Como você quer que ele converse?', 'Exemplo: amigável, com respostas curtas e linguagem simples.', 120]
];
let etapa = 0, perfil = {}, ocupado = false;
try { const salvo = JSON.parse(localStorage.getItem('agente-rascunho') || 'null'); if (salvo && typeof salvo === 'object' && !Array.isArray(salvo)) perfil = salvo; } catch (_) { /* Armazenamento indisponível: o fluxo continua. */ }
function mostrar() {
    $('pergunta').hidden = etapa >= 5;
    $('documentos').hidden = etapa !== 5;
    $('revisao').hidden = etapa !== 6;
    $('progresso').textContent = `Etapa ${etapa + 1} de 7`;
    $('barra').value = etapa + 1;
    if (etapa < 5) {
        const [chave, titulo, ajuda, limite] = perguntas[etapa];
        $('rotulo').textContent = titulo; $('ajuda').textContent = ajuda;
        $('resposta').maxLength = limite; $('resposta').value = perfil[chave] || '';
        $('voltar').hidden = etapa === 0; $('resposta').focus();
    } else if (etapa === 5) $('conhecimento').value = perfil.conhecimento || '';
    else {
        $('instrucoes').value = perfil.instrucoes || '';
        $('nome-agente').value = perfil.nome || `Assistente de ${perfil.loja}`.slice(0, 120);
        $('resumo').textContent = `${perfil.loja} · ${perfil.funcao}`;
    }
}
async function executar(acao) {
    if (ocupado) return;
    ocupado = true; document.querySelectorAll('button').forEach(b => b.disabled = true);
    $('status').textContent = 'Processando…';
    try { await acao(); } catch (erro) { $('status').textContent = erro.message || 'Não foi possível concluir. Tente novamente.'; }
    finally { ocupado = false; document.querySelectorAll('button').forEach(b => b.disabled = false); }
}
async function api(caminho, corpo, arquivo = false) {
    const opcoes = {method: 'POST', body: arquivo ? corpo : JSON.stringify(corpo)};
    if (!arquivo) opcoes.headers = {'Content-Type': 'application/json'};
    const resposta = await fetch(`/api/agente/${caminho}`, opcoes);
    const dados = await resposta.json().catch(() => ({}));
    if (!resposta.ok) throw new Error(dados.erro || dados.message || dados.detail || 'Não foi possível concluir. Confira os dados, o arquivo e a configuração da IA.');
    return dados;
}
$('criacao').addEventListener('submit', evento => {
    evento.preventDefault(); const valor = $('resposta').value.trim();
    if (!valor) { $('resposta').setCustomValidity('Preencha esta resposta.'); $('resposta').reportValidity(); return; }
    perfil[perguntas[etapa][0]] = valor; etapa++; mostrar();
});
$('resposta').addEventListener('input', () => $('resposta').setCustomValidity(''));
$('voltar').onclick = () => { perfil[perguntas[etapa][0]] = $('resposta').value; etapa--; mostrar(); };
$('voltar-documentos').onclick = () => { perfil.conhecimento = $('conhecimento').value; etapa = 4; mostrar(); };
$('editar').onclick = () => { perfil.instrucoes = $('instrucoes').value; perfil.nome = $('nome-agente').value; etapa = 0; mostrar(); };
$('arquivo').onchange = () => executar(async () => {
    const arquivo = $('arquivo').files[0]; if (!arquivo) { $('status').textContent = ''; return; }
    if (!/\.(pdf|xlsx|xls|docx|txt|csv|tsv|md|json)$/i.test(arquivo.name)) throw new Error('Envie PDF, XLSX, XLS, DOCX, TXT, CSV, TSV, MD ou JSON.');
    if (!arquivo.size || arquivo.size > 5 * 1024 * 1024) throw new Error('O arquivo deve conter dados e ter até 5 MB.');
    const form = new FormData(); form.append('arquivo', arquivo);
    const dados = await api('arquivo', form, true);
    const texto = [$('conhecimento').value, dados.texto].filter(Boolean).join('\n\n');
    if (texto.length > 30000) throw new Error('O conjunto de informações deve ter até 30 mil caracteres.');
    $('conhecimento').value = texto; $('arquivos').textContent = `Adicionado: ${arquivo.name}`;
    $('arquivo').value = ''; $('status').textContent = 'Texto carregado. Você pode revisá-lo antes da análise.';
});
$('analisar').onclick = () => executar(async () => {
    perfil.conhecimento = $('conhecimento').value; perfil.mensagem = '';
    const dados = await api('analisar', perfil); perfil.instrucoes = dados.resposta;
    etapa = 6; mostrar(); $('status').textContent = 'Sugestões prontas. Revise as tarefas antes de testar.';
});
$('continuar-sem-ia').onclick = () => {
    perfil.conhecimento = $('conhecimento').value;
    etapa = 6; mostrar();
    $('status').textContent = 'Defina o nome e as orientações do agente antes de salvar.';
};
$('salvar-agente').onclick = () => executar(async () => {
    perfil.nome = $('nome-agente').value.trim();
    perfil.instrucoes = $('instrucoes').value.trim();
    if (!perfil.nome || !perfil.instrucoes) throw new Error('Preencha o nome e as orientações do agente.');
    const dados = {
        nome: perfil.nome, loja: perfil.loja, atividade: perfil.atividade, publico: perfil.publico,
        funcao: perfil.funcao, tom: perfil.tom, conhecimento: perfil.conhecimento || '', instrucoes: perfil.instrucoes
    };
    const resposta = await fetch('/api/agentes', {
        method: 'POST', headers: {'Content-Type': 'application/json', 'X-MindAI-Request': 'true'},
        body: JSON.stringify(dados)
    });
    const agente = await resposta.json().catch(() => ({}));
    if (!resposta.ok || !agente.id) throw new Error(agente.erro || 'Não foi possível salvar o agente. Seus dados continuam nesta página.');
    try { localStorage.removeItem('agente-rascunho'); } catch (_) { /* O agente já foi salvo no servidor. */ }
    window.location.assign(`/agentes/${agente.id}`);
});
$('salvar').onclick = () => {
    perfil.nome = $('nome-agente').value;
    perfil.instrucoes = $('instrucoes').value;
    try { localStorage.setItem('agente-rascunho', JSON.stringify(perfil)); $('status').textContent = 'Rascunho salvo. Ao voltar, suas respostas serão preenchidas.'; }
    catch (_) { $('status').textContent = 'O navegador não permitiu salvar o rascunho.'; }
};
$('teste').onsubmit = evento => {
    evento.preventDefault(); executar(async () => {
        perfil.instrucoes = $('instrucoes').value; perfil.mensagem = $('mensagem').value.trim();
        if (!perfil.mensagem) throw new Error('Escreva uma pergunta.');
        const dados = await api('chat', perfil);
        const item = document.createElement('article'); item.textContent = `Você: ${perfil.mensagem}\n\nAssistente: ${dados.resposta}`;
        $('conversa').appendChild(item); $('mensagem').value = ''; $('status').textContent = 'Teste concluído.';
    });
};
mostrar();
