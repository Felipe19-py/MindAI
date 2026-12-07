let painel;
function configurar() {
    const salva=painel?.habilidades.find(h=>h.id===el('salvas').value);
    const local=(salva?.tarefa || el('tipo').value)==='financeiro';
    el('nova').hidden=el('salvar').hidden=!!salva;
    el('opcoes').hidden=local;
    el('rodar').textContent=local?'Calcular agora':salva?'Executar com IA':'Salvar e executar com IA';
    el('aviso').textContent=local?'Cálculo local em reais. Use ponto para milhar e vírgula para centavos. O resultado fica salvo no H2.':
        'Ao executar, o documento e o perfil serão enviados ao Gemini. O resultado fica salvo no H2.';
}
async function atualizar(id='') {
    const res=await fetch('/api/painel',{cache:'no-store'});
    if (!res.ok) throw Error('Não foi possível abrir o painel.');
    painel=await res.json();
    el('estado').textContent=painel.estado;
    el('metricas').replaceChildren();
    for(const [nome,valor] of Object.entries({'Agentes':painel.agentes.length,'Habilidades':painel.habilidades.length,
        'Análises do painel':painel.total,'Chamados':painel.chamados})) {
        const item=criar('div');
        item.append(criar('span',nome),criar('strong',valor));
        el('metricas').append(item);
    }
    el('salvas').replaceChildren(new Option('Criar nova habilidade',''),...painel.habilidades.map(h=>new Option(h.nome,h.id)));
    el('salvas').value=id;
    el('agentes').replaceChildren(new Option('Assistente geral',''),...painel.agentes.map(a=>new Option(a.nome,a.id)));
    el('historico').replaceChildren();
    if(!painel.historico.length) el('historico').append(criar('p','Execute uma tarefa para consultar o resultado aqui.'));
    for(const h of painel.historico) {
        const btn=criar('button',h.titulo);
        btn.append(criar('span',new Date(h.data).toLocaleString('pt-BR')));
        btn.onclick=()=>mostrar(h.titulo,h.resultado);
        el('historico').append(btn);
    }
    configurar();
}
function mostrar(titulo,texto,b) {
    el('resultado').hidden=false;
    el('titulo').textContent=titulo;
    formatar(el('relato'),texto);
    el('grafico').replaceChildren();
    el('baixar').replaceChildren();
    if(b) barras(el('grafico'),b.linhas.map(l=>l.periodo),b.linhas.map(l=>l.saldo));
    exportar(el('baixar'),titulo,b?tabela({...b,resumoTexto:texto}):texto);
    el('resultado').scrollIntoView({block:'start'});
}
function sugerir() {
    const s=el('dados').value.trim();
    if (!s) throw Error('Inclua um documento ou cole os dados primeiro.');
    const fin=/receita[s]?[\t;,]|orçamento[\t;,]/i.test(s);
    const tarefas=/prazo|responsável|reunião|pendência/i.test(s);
    el('salvas').value='';
    el('tipo').value=fin?'financeiro':tarefas?'tarefas':'resumo';
    el('nome').value=fin?'Fechamento financeiro':tarefas?'Plano de ação':'Resumo de documento';
    configurar();
    el('feedback').textContent='Sugestão baseada nos campos e palavras do documento. Revise a tarefa antes de salvar.';
}
function acao(id,fn,saida='feedback') {
    el(id).onclick=async()=>{
        el(saida).textContent='Processando…';
        el('rodar').disabled=el('salvar').disabled=el(id).disabled=true;
        try {await fn();}
        catch(e){el(saida).textContent=e.message;}
        finally {el('rodar').disabled=el('salvar').disabled=el(id).disabled=false;}
    };
}
async function salvar() {
    const nome=el('nome').value.trim();
    if (!nome) throw Error('Dê um nome à habilidade.');
    const tarefa=el('tipo').value;
    const r=await enviar('/api/painel/habilidade',{nome,tarefa,
        regras:tarefa==='financeiro'?'':el('regras').value,agente:tarefa==='financeiro'?null:el('agentes').value||null});
    await atualizar(r.id);
    el('feedback').textContent='Habilidade salva. Você pode reutilizá-la com novos dados.';
    return r.id;
}
el('salvas').onchange=el('tipo').onchange=configurar;
acao('sugerirIA',async()=>{
    const texto=el('dados').value.trim();
    if(!texto) throw Error('Inclua um documento para receber sugestões.');
    el('sugestoes').replaceChildren();
    const r=await enviar('/api/painel/sugerir',{texto});
    el('estado').textContent='Última consulta do painel concluída';
    for(const item of r.sugestoes) {
        const btn=criar('button',item);
        btn.onclick=()=>{
            el('salvas').value='';
            el('tipo').value='personalizada';
            el('nome').value=item.slice(0,65);
            el('regras').value=item;
            configurar();
            el('nome').focus();
        };
        el('sugestoes').append(btn);
    }
    el('feedback').textContent='Escolha uma sugestão e revise as orientações.';
});
acao('salvar',salvar);
acao('detectar',sugerir);
acao('exemplo',()=>{
    el('dados').value='Mês;Receita;Despesa\nJaneiro;85000;62000\nFevereiro;92000;58000\nMarço;78000;71000\nAbril;95000;64000\nMaio;110000;72000\nJunho;88000;69000';
    sugerir();
});
acao('guardar',async()=>{
    await enviar('/api/painel/empresa',{perfil:el('perfil').value});
    el('confirmacao').textContent='Perfil salvo para este navegador.';
},'confirmacao');
acao('rodar',async()=>{
    const texto=el('dados').value.trim();
    if (!texto) throw Error('Informe os dados para a análise.');
    const id=el('salvas').value || (el('tipo').value==='financeiro'?null:await salvar());
    el('feedback').textContent='Analisando…';
    let r;
    try {r=await enviar('/api/painel/executar',{id,texto});}
    finally {await atualizar(id||'');}
    el('feedback').textContent='Análise concluída.';
    mostrar(painel.habilidades.find(h=>h.id===id)?.nome||'Balanço financeiro',r.texto,r.balanco);
});
for (const id of ['anexo','ref']) el(id).onchange=async()=>{
    const arquivo=el(id).files[0];
    if(!arquivo)return;
    const aviso=el(id==='ref'?'confirmacao':'feedback');
    aviso.textContent='Lendo documento…';
    try {
        const form=new FormData();
        form.append('arquivo',arquivo);
        const {texto}=await enviar('/api/agente/arquivo',form);
        if(id==='ref') {
            const perfil=(el('perfil').value+'\n'+texto).trim();
            if(perfil.length>12000) throw Error('O perfil aceita até 12 mil caracteres.');
            el('perfil').value=perfil;
            aviso.textContent='Revise o texto e salve o perfil.';
        } else {
            el('dados').value=texto;
            if(!el('salvas').value) sugerir();
            else aviso.textContent='Documento pronto para executar.';
        }
    } catch(e){aviso.textContent=e.message;}
    el(id).value='';
};
atualizar().then(()=>el('perfil').value=painel.perfil).catch(e=>el('estado').textContent=e.message);
