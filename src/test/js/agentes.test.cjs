const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

function tela(script, resposta) {
    const elementos = new Map(), requisicoes = [], destinos = [], removidos = [];
    function elemento(id) {
        if (!elementos.has(id)) elementos.set(id, {
            value: '', files: [], dataset: {id: 'agente-de-teste'}, disabled: false, children: [],
            focus() {}, remove() { this.removido = true; },
            addEventListener(evento, acao) { this[evento] = acao; },
            append(...filhos) { this.children.push(...filhos); }, appendChild(filho) { this.children.push(filho); },
            querySelectorAll() { return [elemento('btn-enviar'), elemento('btn-upload'), elemento('file-upload')]; }
        });
        return elementos.get(id);
    }
    const contexto = vm.createContext({
        document: {getElementById: elemento, querySelectorAll: () => [], createElement: () => elemento(Symbol())},
        window: {location: {assign: caminho => destinos.push(caminho)}},
        localStorage: {getItem: () => null, removeItem: chave => removidos.push(chave)},
        FormData: class {
            constructor() { this.campos = new Map(); }
            append(nome, valor) { this.campos.set(nome, valor); }
        },
        fetch: async (url, opcoes) => {
            requisicoes.push({url, opcoes});
            return {ok: resposta.ok, json: async () => resposta.dados};
        }
    });
    vm.runInContext(fs.readFileSync(path.join(__dirname, '../../main/resources/static/js', script), 'utf8'), contexto);
    return {elemento, requisicoes, destinos, removidos};
}

function preencherCriacao(pagina) {
    const e = pagina.elemento;
    for (const resposta of ['Minha loja', 'Bolos', 'Clientes locais', 'Tirar dúvidas', 'Amigável']) {
        e('resposta').value = resposta;
        e('criacao').submit({preventDefault() {}});
    }
    e('conhecimento').value = 'Pedidos com dois dias de antecedência.';
    e('continuar-sem-ia').onclick();
    e('nome-agente').value = 'Atendimento da confeitaria';
    e('instrucoes').value = 'Consulte o cardápio e explique como encomendar.';
}

test('salvar agente envia perfil e documentos ao servidor e abre o chat permanente', async () => {
    const pagina = tela('agente.js', {ok: true, dados: {id: 'id-salvo'}});
    preencherCriacao(pagina);
    assert.equal(pagina.requisicoes.length, 0);
    await pagina.elemento('salvar-agente').onclick();
    const pedido = pagina.requisicoes[0];
    assert.equal(pedido.url, '/api/agentes');
    assert.equal(pedido.opcoes.headers['X-MindAI-Request'], 'true');
    const dados = JSON.parse(pedido.opcoes.body);
    assert.equal(dados.nome, 'Atendimento da confeitaria');
    assert.equal(dados.conhecimento, 'Pedidos com dois dias de antecedência.');
    assert.equal(dados.loja, 'Minha loja');
    assert.deepEqual(pagina.destinos, ['/agentes/id-salvo']);
    assert.deepEqual(pagina.removidos, ['agente-rascunho']);
});

test('falha ao salvar mantém os campos e não apaga o rascunho', async () => {
    const pagina = tela('agente.js', {ok: false, dados: {erro: 'Não foi possível salvar.'}});
    preencherCriacao(pagina);
    await pagina.elemento('salvar-agente').onclick();
    assert.equal(pagina.elemento('nome-agente').value, 'Atendimento da confeitaria');
    assert.equal(pagina.elemento('status').textContent, 'Não foi possível salvar.');
    assert.equal(pagina.destinos.length, 0);
    assert.equal(pagina.removidos.length, 0);
});

test('nome e orientações vazios impedem o salvamento', async () => {
    const pagina = tela('agente.js', {ok: true, dados: {id: 'id-salvo'}});
    preencherCriacao(pagina);
    pagina.elemento('nome-agente').value = '';
    await pagina.elemento('salvar-agente').onclick();
    assert.equal(pagina.requisicoes.length, 0);
    assert.match(pagina.elemento('status').textContent, /nome e as orientações/);
});

const mensagens = [
    {remetente: 'USUARIO', conteudo: 'Como encomendar?'},
    {remetente: 'IA', conteudo: 'Envie o pedido com antecedência.'}
];

test('chat próprio usa a rota do agente e mostra as mensagens salvas como texto', async () => {
    const pagina = tela('agente-chat.js', {ok: true, dados: {mensagens}});
    pagina.elemento('chat-input').value = 'Como encomendar?';
    await pagina.elemento('conversar').submit({preventDefault() {}});
    assert.equal(pagina.requisicoes[0].url, '/api/agentes/agente-de-teste/chat');
    assert.equal(pagina.requisicoes[0].opcoes.headers['X-MindAI-Request'], 'true');
    assert.equal(pagina.elemento('chat-messages').children.length, 2);
    assert.equal(pagina.elemento('chat-messages').children[1].children[1].textContent, mensagens[1].conteudo);
    assert.equal(pagina.elemento('chat-input').value, '');
    assert.equal(pagina.elemento('chat-status').textContent, 'Conversa salva.');
});

test('chat próprio envia anexo e pergunta juntos', async () => {
    const pagina = tela('agente-chat.js', {ok: true, dados: {mensagens}});
    const arquivo = {name: 'catalogo.xlsx', size: 1000};
    pagina.elemento('file-upload').files = [arquivo];
    pagina.elemento('chat-input').value = 'Resuma o catálogo';
    await pagina.elemento('conversar').submit({preventDefault() {}});
    const pedido = pagina.requisicoes[0];
    assert.equal(pedido.url, '/api/agentes/agente-de-teste/chat/arquivo');
    assert.equal(pedido.opcoes.body.campos.get('arquivo'), arquivo);
    assert.equal(pedido.opcoes.body.campos.get('mensagem'), 'Resuma o catálogo');
});

test('falha no chat mantém pergunta e anexo para tentar novamente', async () => {
    const pagina = tela('agente-chat.js', {ok: false, dados: {erro: 'A IA está indisponível.'}});
    pagina.elemento('file-upload').files = [{name: 'regras.pdf', size: 1000}];
    pagina.elemento('file-upload').value = 'regras.pdf';
    pagina.elemento('chat-input').value = 'Resuma as regras';
    await pagina.elemento('conversar').submit({preventDefault() {}});
    assert.equal(pagina.elemento('file-upload').value, 'regras.pdf');
    assert.equal(pagina.elemento('chat-input').value, 'Resuma as regras');
    assert.equal(pagina.elemento('btn-enviar').disabled, false);
    assert.equal(pagina.elemento('chat-status').textContent, 'A IA está indisponível.');
});
