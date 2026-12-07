const el = id => document.getElementById(id);
const criar = (tag, texto='') => {
    const item = document.createElement(tag);
    item.textContent = texto;
    return item;
};
async function enviar(url, corpo) {
    const arquivo = corpo instanceof FormData;
    const res = await fetch(url, {method:'POST', headers:{'X-MindAI-Request':'true',
        ...(arquivo ? {} : {'Content-Type':'application/json'})},body:arquivo ? corpo : JSON.stringify(corpo)});
    if (res.ok && url.startsWith('/api/exportar/')) return res.blob();
    const dados = await res.json().catch(()=>({}));
    if (!res.ok || dados.erro) throw Error(dados.erro || 'Confira os campos e tente novamente.');
    return dados;
}
function formatar(destino, texto) {
    destino.replaceChildren();
    for (const trecho of texto.split(/(\*\*[^*\n]+\*\*)/g)) {
        if (trecho.startsWith('**') && trecho.endsWith('**') && trecho.length>4)
            destino.append(criar('b',trecho.slice(2,-2)));
        else destino.append(document.createTextNode(trecho));
    }
}
function exportar(destino, titulo, texto) {
    const acoes = criar('div');
    acoes.className='exportar';
    for (const formato of ['docx','xlsx','pdf']) {
        const btn=criar('button',formato==='pdf'?'Imprimir / PDF':formato==='docx'?'Word':'Excel');
        btn.type='button';
        btn.onclick=async()=>{
            if(formato==='pdf') {
                const folha=criar('article');
                folha.id='impressao';
                folha.append(criar('h1','MindAI · '+titulo),criar('div',texto));
                document.body.append(folha);
                window.print();
                folha.remove();
                return;
            }
            try {
                const blob=await enviar('/api/exportar/'+formato,{titulo,texto});
                const link=criar('a');
                link.href=URL.createObjectURL(blob);
                link.download='MindAI.'+formato;
                link.click();
                setTimeout(()=>URL.revokeObjectURL(link.href),30000);
            } catch(e) {alert(e.message);}
        };
        acoes.append(btn);
    }
    destino.append(acoes);
}
function barras(destino, nomes, valores) {
    const max=Math.max(1,...valores.map(Math.abs));
    const moeda=new Intl.NumberFormat('pt-BR',{style:'currency',currency:'BRL'});
    const bloco=criar('div');
    bloco.className='barras';
    valores.forEach((v,i)=>{
        const linha=criar('div');
        const barra=criar('i');
        barra.style.width=Math.abs(v)*100/max+'%';
        if(v<0) barra.style.background='#b84438';
        const trilho=criar('span');
        trilho.append(barra);
        linha.append(criar('span',nomes[i]),trilho,criar('b',moeda.format(v)));
        bloco.append(linha);
    });
    destino.append(bloco);
}
function tabela(b) {
    return b.resumoTexto+'\n\nPeríodo  |  Entrada  |  Saída  |  Saldo\n'+
        b.linhas.map(l=>[l.periodo,...[l.entrada,l.saida,l.saldo].map(v=>v.toFixed(2))].join('  |  ')).join('\n');
}
async function calcularLocal() {
    try {
        const r=await enviar('/api/painel/executar',{texto:el('dados-grafico').value});
        const b=r.balanco;
        adicionarMensagem(r.texto,'ia');
        const box=criar('div');
        box.className='chart-container';
        box.append(criar('h4',b.orcamento?'Saldo do orçamento':'Resultado por período'));
        barras(box,b.linhas.map(l=>l.periodo),b.linhas.map(l=>l.saldo));
        exportar(box,'Balanço',tabela({...b,resumoTexto:r.texto}));
        el('chat-messages').append(box);
        box.scrollIntoView({block:'nearest'});
    } catch(e) {adicionarMensagem(e.message,'erro');}
}
