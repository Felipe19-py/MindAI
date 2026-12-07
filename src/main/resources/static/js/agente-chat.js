'use strict';
const chat = document.getElementById('agente-chat');
const formulario = document.getElementById('conversar');
const entrada = document.getElementById('chat-input');
const anexo = document.getElementById('file-upload');
const statusChat = document.getElementById('chat-status');
const mensagens = document.getElementById('chat-messages');
let enviando = false;
for(const linha of document.querySelectorAll('article.msg-ia .agente-mensagem')){
    const original=linha.textContent;
    formatar(linha,original);
    exportar(linha.parentElement,'Conversa com agente',original);
}

function adicionarMensagemAgente(mensagem) {
    const item = document.createElement('article');
    item.className = mensagem.remetente === 'USUARIO' ? 'msg msg-user' : 'msg msg-ia';
    const autor = document.createElement('strong');
    autor.textContent = mensagem.remetente === 'USUARIO' ? 'Você' : 'Assistente';
    const texto = document.createElement('p');
    texto.className = 'agente-mensagem';
    formatar(texto,mensagem.conteudo);
    item.append(autor, texto);
    if(mensagem.remetente==='IA') exportar(item,'Conversa com agente',mensagem.conteudo);
    mensagens.appendChild(item);
}

async function enviarMensagemAgente(evento) {
    evento.preventDefault();
    if (enviando) return;
    const valorOriginal = entrada.value;
    const arquivo = anexo.files[0];
    const mensagem = valorOriginal.trim() || (arquivo ? 'Analise o documento anexado.' : '');
    if (!mensagem) { statusChat.textContent = 'Escreva uma pergunta ou selecione um arquivo.'; return; }
    if (arquivo && (!/\.(pdf|xlsx|xls|docx|txt|csv|tsv|md|json)$/i.test(arquivo.name)
            || !arquivo.size || arquivo.size > 5 * 1024 * 1024)) {
        statusChat.textContent = 'Selecione um documento em um dos formatos aceitos, com conteúdo e até 5 MB.';
        return;
    }
    const opcoes = {method: 'POST', headers: {'X-MindAI-Request': 'true'}};
    if (arquivo) {
        const dados = new FormData(); dados.append('arquivo', arquivo); dados.append('mensagem', mensagem);
        opcoes.body = dados;
    } else {
        opcoes.headers['Content-Type'] = 'application/json';
        opcoes.body = JSON.stringify({mensagem});
    }
    enviando = true;
    const controles = formulario.querySelectorAll('button, input');
    controles.forEach(controle => controle.disabled = true);
    statusChat.textContent = 'Preparando resposta…';
    try {
        const resposta = await fetch(`/api/agentes/${chat.dataset.id}/chat${arquivo ? '/arquivo' : ''}`, opcoes);
        const dados = await resposta.json().catch(() => ({}));
        if (!resposta.ok || !Array.isArray(dados.mensagens)) {
            throw new Error(dados.erro || dados.message || 'Não foi possível enviar. Tente novamente.');
        }
        document.getElementById('chat-vazio')?.remove();
        dados.mensagens.forEach(adicionarMensagemAgente);
        if (entrada.value === valorOriginal) entrada.value = '';
        anexo.value = '';
        mensagens.scrollTop = mensagens.scrollHeight;
        statusChat.textContent = 'Conversa salva.';
    } catch (erro) {
        statusChat.textContent = erro.message;
    } finally {
        enviando = false;
        controles.forEach(controle => controle.disabled = false);
    }
}

function fazerUpload() { formulario.requestSubmit(); }
formulario.addEventListener('submit', enviarMensagemAgente);
entrada.addEventListener('keydown', evento => {
    if (evento.key === 'Enter' && !evento.shiftKey) { evento.preventDefault(); formulario.requestSubmit(); }
});
mensagens.scrollTop = mensagens.scrollHeight;
