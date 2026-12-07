/* ═══════════════════════════════════════════════════════════
   TCC — Sistema Corporativo com IA
   JavaScript principal: chat, upload, gráficos
   ═══════════════════════════════════════════════════════════ */

// Gráfico atual (Chart.js) — referência global para poder destruir antes de recriar
let chartAtual = null;
let uploadEmAndamento = false;

// ── Função principal de chat ──────────────────────────────
/**
 * Envia a mensagem do usuário para o backend e exibe a resposta.
 * @param {string} setor - RH, TI ou FINANCEIRO
 */
async function enviarMensagem(setor) {
    if (document.getElementById('file-upload')?.files?.length) {
        await fazerUpload(setor);
        return;
    }
    const input     = document.getElementById('chat-input');
    const mensagem  = input.value.trim();
    if (!mensagem) return;

    const dadosExtra = document.getElementById('dados-extra')?.value || '';

    // Exibe mensagem do usuário na tela
    adicionarMensagem(mensagem, 'usuario');
    input.value = '';

    // Mostra indicador de "digitando..."
    const typingId = mostrarTyping();

    try {
        const response = await fetch('/api/chat', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ mensagem, setor, dadosExtra })
        });

        const data = await response.json();
        removerTyping(typingId);

        if (data.sucesso) {
            adicionarMensagem(data.resposta, 'ia');

            // Se a resposta tiver dados de gráfico, renderiza
            if (data.tipoResposta === 'GRAFICO' && data.dadosGrafico) {
                renderizarGrafico(data.dadosGrafico);
            }
        } else {
            adicionarMensagem('❌ Erro: ' + data.erro, 'erro');
        }
    } catch (err) {
        removerTyping(typingId);
        adicionarMensagem('❌ Falha na conexão: ' + err.message, 'erro');
    }
}

// ── Geração de gráfico ────────────────────────────────────
/**
 * Solicita gráfico específico para dados financeiros.
 */
async function gerarGrafico() {
    const dados = document.getElementById('dados-grafico')?.value?.trim();
    if (!dados) {
        alert('Cole os dados financeiros no campo acima para gerar o gráfico.');
        return;
    }

    const typingId = mostrarTyping();

    try {
        const response = await fetch('/api/financeiro/grafico', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ mensagem: dados, setor: 'FINANCEIRO' })
        });

        const data = await response.json();
        removerTyping(typingId);

        if (data.sucesso) {
            adicionarMensagem(data.resposta, 'ia');
            if (data.dadosGrafico) renderizarGrafico(data.dadosGrafico);
        } else {
            adicionarMensagem('❌ ' + data.erro, 'erro');
        }
    } catch (err) {
        removerTyping(typingId);
        adicionarMensagem('❌ Erro: ' + err.message, 'erro');
    }
}

/**
 * Renderiza um gráfico Chart.js a partir dos dados da IA.
 * @param {Object} dadosGrafico - { tipo, titulo, labels, valores, cores }
 */
function renderizarGrafico(dadosGrafico) {
    // Cria o container do gráfico se não existir
    let container = document.getElementById('grafico-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'grafico-container';
        container.className = 'chart-container';
        container.innerHTML = `
            <h4 style="margin-bottom:1rem;color:var(--text)"></h4>
            <canvas id="meu-grafico"></canvas>
        `;
        document.getElementById('chat-messages').appendChild(container);
    } else {
        container.querySelector('h4').textContent = dadosGrafico.titulo || 'Gráfico';
    }

    // Destrói gráfico anterior se existir (evita conflito Chart.js)
    if (chartAtual) { chartAtual.destroy(); chartAtual = null; }

    container.querySelector('h4').textContent = dadosGrafico.titulo || 'Gráfico';
    container.querySelector('.barras')?.remove();
    container.querySelector('canvas').hidden = !window.Chart;
    if (!window.Chart) {
        barras(container,dadosGrafico.labels,dadosGrafico.valores);
        return;
    }
    const ctx = document.getElementById('meu-grafico').getContext('2d');

    chartAtual = new Chart(ctx, {
        type: dadosGrafico.tipo || 'bar',
        data: {
            labels: dadosGrafico.labels || [],
            datasets: [{
                label: dadosGrafico.titulo || 'Dados',
                data: dadosGrafico.valores || [],
                backgroundColor: dadosGrafico.cores || ['rgba(54,162,235,0.8)'],
                borderColor: (dadosGrafico.cores || ['rgba(54,162,235,1)']).map(c => c.replace('0.8','1')),
                borderWidth: 2,
                borderRadius: 6,   // bordas arredondadas (somente bar)
            }]
        },
        options: {
            responsive: true,
            plugins: {
                legend: { display: dadosGrafico.tipo === 'pie' || dadosGrafico.tipo === 'doughnut' },
                tooltip: {
                    callbacks: {
                        label: ctx => ' ' + ctx.parsed.y?.toLocaleString('pt-BR') || ctx.parsed
                    }
                }
            },
            scales: dadosGrafico.tipo === 'pie' || dadosGrafico.tipo === 'doughnut' ? {} : {
                y: { beginAtZero: true, grid: { color: 'rgba(0,0,0,.05)' } },
                x: { grid: { display: false } }
            }
        }
    });

    // Rola até o gráfico
    container.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

// ── Criação de ticket ─────────────────────────────────────
/**
 * Cria um ticket de TI com classificação automática da IA.
 */
async function criarTicket() {
    const titulo      = document.getElementById('ticket-titulo')?.value?.trim();
    const descricao   = document.getElementById('ticket-descricao')?.value?.trim();
    const solicitante = document.getElementById('ticket-solicitante')?.value?.trim();

    if (!titulo || !descricao) {
        alert('Preencha o título e a descrição do ticket.');
        return;
    }

    const btn = document.getElementById('btn-criar-ticket');
    if (btn) { btn.disabled = true; btn.textContent = 'Classificando...'; }

    try {
        const response = await fetch('/api/ti/ticket', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ titulo, descricao, solicitante: solicitante || 'Anônimo' })
        });

        const data = await response.json();

        if (data.sucesso) {
            adicionarMensagem(data.resposta, 'ia');
            // Limpa o formulário
            document.getElementById('ticket-titulo').value    = '';
            document.getElementById('ticket-descricao').value = '';
            // Recarrega a lista de tickets
            if (typeof carregarTickets === 'function') carregarTickets();
        } else {
            adicionarMensagem('❌ ' + data.erro, 'erro');
        }
    } catch (err) {
        adicionarMensagem('❌ Erro: ' + err.message, 'erro');
    } finally {
        if (btn) { btn.disabled = false; btn.textContent = '🎫 Criar Ticket com IA'; }
    }
}

// ── Upload de arquivo ─────────────────────────────────────
/**
 * Faz upload de um arquivo e envia para análise da IA.
 * @param {string} setor - setor de destino
 */
async function fazerUpload(setor) {
    if (uploadEmAndamento) return;
    const fileInput = document.getElementById('file-upload');
    const input = document.getElementById('chat-input');
    const mensagem = input?.value || '';
    const instrucao = mensagem.trim()
                   || 'Analise este arquivo e forneça insights relevantes.';

    if (!fileInput?.files?.length) {
        alert('Selecione um arquivo primeiro.');
        return;
    }

    const arquivo = fileInput.files[0];
    if (!/\.(pdf|xlsx|xls|docx|txt|csv|tsv|md|json)$/i.test(arquivo.name)) {
        adicionarMensagem('Formato não aceito. Envie PDF, XLSX, XLS, DOCX, TXT, CSV, TSV, MD ou JSON.', 'erro');
        return;
    }
    if (!arquivo.size || arquivo.size > 5 * 1024 * 1024) {
        adicionarMensagem('Selecione um arquivo que não esteja vazio e tenha até 5 MB.', 'erro');
        return;
    }
    adicionarMensagem(`📎 Enviando arquivo: ${arquivo.name}`, 'usuario');

    const formData = new FormData();
    formData.append('arquivo', arquivo);
    formData.append('instrucao', instrucao);

    const typingId = mostrarTyping();
    const botao = document.getElementById('btn-upload');
    uploadEmAndamento = true;
    fileInput.disabled = true;
    if (botao) botao.disabled = true;

    try {
        const response = await fetch(`/api/upload/${setor}`, {
            method: 'POST',
            body: formData
        });

        const data = await response.json().catch(() => ({}));
        if (!response.ok || !data.sucesso) {
            throw new Error(data.erro || data.detail || data.message || 'Não foi possível analisar o arquivo. Tente novamente.');
        }
        adicionarMensagem(data.resposta, 'ia');
        if (data.tipoResposta === 'GRAFICO' && data.dadosGrafico) {
            renderizarGrafico(data.dadosGrafico);
        }
        fileInput.value = '';
        if (input && input.value === mensagem) input.value = '';
    } catch (err) {
        adicionarMensagem('❌ Erro no upload: ' + err.message, 'erro');
    } finally {
        removerTyping(typingId);
        uploadEmAndamento = false;
        fileInput.disabled = false;
        if (botao) botao.disabled = false;
    }
}

// ── Utilitários de UI ─────────────────────────────────────

function adicionarMensagem(texto, tipo) {
    const container = document.getElementById('chat-messages');
    if (!container) return;

    const div = document.createElement('div');
    div.className = `msg ${tipo === 'usuario' ? 'msg-user' : tipo === 'erro' ? 'msg-error msg-ia' : 'msg-ia'}`;

    if (tipo === 'ia') {
        const corpo = criar('span');
        formatar(corpo,texto);
        div.append(criar('strong','MindAI'),corpo);
        exportar(div,document.title,texto);
    } else {
        div.textContent = texto;
    }

    container.appendChild(div);
    container.scrollTop = container.scrollHeight;
}

function mostrarTyping() {
    const container = document.getElementById('chat-messages');
    if (!container) return null;

    const id = 'typing-' + Date.now();
    const div = document.createElement('div');
    div.id = id;
    div.className = 'msg msg-ia';
    div.innerHTML = '<div class="typing"><span></span><span></span><span></span></div>';
    container.appendChild(div);
    container.scrollTop = container.scrollHeight;
    return id;
}

function removerTyping(id) {
    if (id) document.getElementById(id)?.remove();
}

function escapeHtml(texto) {
    return texto
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/\n/g, '<br>');
}

// Envia ao pressionar Enter (sem Shift)
document.addEventListener('DOMContentLoaded', () => {
    const input = document.getElementById('chat-input');
    if (input) {
        input.addEventListener('keydown', e => {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                const setor = input.dataset.setor;
                if (setor) enviarMensagem(setor);
            }
        });
    }
});

// Preenche o campo de input com um prompt rápido
function usarPromptRapido(texto) {
    const input = document.getElementById('chat-input');
    if (input) { input.value = texto; input.focus(); }
}
