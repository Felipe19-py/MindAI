const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const vm = require('node:vm');

function pagina(script, resposta = {ok: true, dados: {sucesso: true, resposta: 'Análise pronta'}}) {
    const elementos = new Map();
    const requisicoes = [];
    const mensagens = [];
    const elemento = id => {
        if (!elementos.has(id)) elementos.set(id, {value: '', files: [], disabled: false, focus() {}, addEventListener() {}});
        return elementos.get(id);
    };
    const contexto = vm.createContext({
        document: {getElementById: elemento, addEventListener() {}, querySelectorAll: () => []},
        localStorage: {getItem: () => null},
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
    contexto.adicionarMensagem = (texto, tipo) => mensagens.push({texto, tipo});
    contexto.mostrarTyping = () => null;
    contexto.removerTyping = () => {};
    return {contexto, elemento, requisicoes, mensagens};
}

test('Enviar encaminha o arquivo selecionado com a pergunta para o setor correto', async () => {
    const {contexto, elemento, requisicoes} = pagina('app.js');
    const arquivo = {name: 'relatorio.pdf', size: 4 * 1024 * 1024};
    elemento('file-upload').files = [arquivo];
    elemento('file-upload').value = 'relatorio.pdf';
    elemento('chat-input').value = 'Resuma este relatório';
    await contexto.enviarMensagem('TI');
    assert.equal(requisicoes.length, 1);
    assert.equal(requisicoes[0].url, '/api/upload/TI');
    assert.equal(requisicoes[0].opcoes.body.campos.get('arquivo'), arquivo);
    assert.equal(requisicoes[0].opcoes.body.campos.get('instrucao'), 'Resuma este relatório');
    assert.equal(elemento('file-upload').value, '');
    assert.equal(elemento('chat-input').value, '');
    assert.equal(elemento('file-upload').disabled, false);
});

test('falha de leitura preserva arquivo e pergunta e mostra o motivo retornado', async () => {
    const {contexto, elemento, mensagens} = pagina('app.js', {ok: false, dados: {sucesso: false, erro: 'O PDF precisa de OCR.'}});
    elemento('file-upload').files = [{name: 'digitalizado.pdf', size: 1000}];
    elemento('file-upload').value = 'digitalizado.pdf';
    elemento('chat-input').value = 'Resuma as regras';
    await contexto.fazerUpload('RH');
    assert.equal(elemento('file-upload').value, 'digitalizado.pdf');
    assert.equal(elemento('chat-input').value, 'Resuma as regras');
    assert.equal(elemento('file-upload').disabled, false);
    assert.equal(elemento('btn-upload').disabled, false);
    assert.match(mensagens.at(-1).texto, /O PDF precisa de OCR/);
});

test('arquivo acima de 5 MB é recusado antes do envio', async () => {
    const {contexto, elemento, requisicoes, mensagens} = pagina('app.js');
    elemento('file-upload').files = [{name: 'grande.xlsx', size: 5 * 1024 * 1024 + 1}];
    await contexto.fazerUpload('FINANCEIRO');
    assert.equal(requisicoes.length, 0);
    assert.match(mensagens.at(-1).texto, /5 MB/);
});

test('mensagem sem anexo continua usando o chat normal', async () => {
    const {contexto, elemento, requisicoes} = pagina('app.js');
    elemento('chat-input').value = 'Como organizar as despesas?';
    await contexto.enviarMensagem('FINANCEIRO');
    assert.equal(requisicoes[0].url, '/api/chat');
    assert.equal(JSON.parse(requisicoes[0].opcoes.body).mensagem, 'Como organizar as despesas?');
});

test('criação do agente aceita Excel acima do antigo limite e mantém o texto anterior', async () => {
    const {elemento, requisicoes} = pagina('agente.js', {ok: true, dados: {texto: 'Dados da planilha'}});
    elemento('arquivo').files = [{name: 'catalogo.xlsx', size: 4 * 1024 * 1024}];
    elemento('conhecimento').value = 'Regras do negócio';
    await elemento('arquivo').onchange();
    assert.equal(requisicoes[0].url, '/api/agente/arquivo');
    assert.equal(elemento('conhecimento').value, 'Regras do negócio\n\nDados da planilha');
});

test('criação do agente mostra o erro de extração sem apagar o conhecimento', async () => {
    const {elemento} = pagina('agente.js', {ok: false, dados: {erro: 'O arquivo está protegido por senha.'}});
    elemento('arquivo').files = [{name: 'protegido.pdf', size: 1000}];
    elemento('conhecimento').value = 'Informações preservadas';
    await elemento('arquivo').onchange();
    assert.equal(elemento('conhecimento').value, 'Informações preservadas');
    assert.equal(elemento('status').textContent, 'O arquivo está protegido por senha.');
});
