(() => {
  const list = document.querySelector('#lista-leads');
  const notice = document.querySelector('#aviso-leads');
  const search = document.querySelector('#busca-leads');
  const refresh = document.querySelector('#atualizar-leads');
  const form = document.querySelector('#form-lead');
  const formNotice = document.querySelector('#aviso-form-lead');
  const submit = form.querySelector('button[type="submit"]');
  const exclusoes = window.exclusoesPainel;
  const clientesPainel = document.querySelector('#clientes-painel');
  const clientesLista = document.querySelector('#lista-clientes');
  const clientesBusca = document.querySelector('#busca-clientes');
  const clientesAviso = document.querySelector('#aviso-clientes');
  const planosPainel = document.querySelector('#planos-cliente');
  const planosTitulo = document.querySelector('#titulo-planos-cliente');
  const planosClienteNome = document.querySelector('#nome-cliente-planos');
  const planosFechar = document.querySelector('#fechar-planos-cliente');
  const planosForm = document.querySelector('#form-plano-cliente');
  const planosCampos = planosForm.querySelector('fieldset');
  const planosAviso = document.querySelector('#aviso-planos-cliente');
  const planosLista = document.querySelector('#lista-planos-cliente');
  const situacoesPlano = { ATIVO: 'Ativo', SUSPENSO: 'Suspenso', ENCERRADO: 'Encerrado' };
  let items = [], loaded = false;
  let clientes = [];
  let selecaoPlanos = null;

  function element(tag, value, cls) {
    const node = document.createElement(tag);
    node.textContent = value;
    if (cls) node.className = cls;
    return node;
  }
  function render() {
    const query = search.value.trim().toLowerCase();
    const filtered = items.filter(x => `${x.nome || ''} ${x.contato || ''}`.toLowerCase().includes(query));
    list.replaceChildren();
    if (!filtered.length) {
      list.append(element('p', items.length ? 'Nenhum lead encontrado.' : 'Nenhum lead cadastrado ainda.', 'lead-empty'));
      return;
    }
    for (const lead of filtered) {
      const card = element('article', '', 'lead-card');
      card.append(element('h2', lead.nome || 'Nome não informado'), element('p', lead.contato, 'lead-contact'));
      const data = element('dl', '', 'lead-data');
      for (const [key, value] of [['Origem', lead.origem], ['Necessidade', lead.necessidade]]) {
        const row = document.createElement('div');
        row.append(element('dt', key), element('dd', value || 'Não informado'));
        data.append(row);
      }
      card.append(data);
      const resumo = element('p', 'Carregando resumo…', 'lead-contact');
      const selecionar = document.createElement('select');
      selecionar.setAttribute('aria-label', `Conversa de ${lead.nome || 'lead'}`);
      const inicial = element('option', 'Selecione uma conversa'); inicial.value = ''; selecionar.append(inicial);
      const vincular = element('button', 'Vincular conversa', 'button secondary'); vincular.type = 'button'; vincular.disabled = true;
      const avisoVinculo = element('p', '', 'lead-contact');
      async function carregarResumo() {
        try {
          const response = await fetch(`/api/leads/${lead.id}/conversa`, {cache:'no-store'});
          if (!response.ok) throw Error();
          const dados = await response.json();
          const trecho = dados.resumo?.trechoInicialCliente?.trecho;
          resumo.replaceChildren();
          if (!dados.resumo) { resumo.textContent = 'Nenhuma conversa vinculada.'; return; }
          resumo.append(element('strong', 'Resumo da conversa'));
          resumo.append(element('span', trecho ? `Primeira mensagem: ${trecho}` : 'Sem mensagem inicial do cliente.'));
          for (const mensagem of dados.resumo.mensagensRecentes || []) {
            const autores = {CLIENTE:'Cliente', CHATBOT:'Chatbot', ATENDENTE:'Atendente'};
            resumo.append(element('span', `${autores[mensagem.remetente] || 'Mensagem'}: ${mensagem.trecho}`));
          }
        } catch { resumo.textContent = 'Não foi possível carregar o resumo.'; }
      }
      selecionar.addEventListener('change', () => { vincular.disabled = !selecionar.value; });
      vincular.addEventListener('click', async () => {
        if (!selecionar.value) return;
        vincular.disabled = true; avisoVinculo.textContent = 'Salvando vínculo…';
        try {
          const token = await fetch('/csrf-token', {cache:'no-store'}); if (!token.ok) throw Error();
          const csrf = await token.json();
          const response = await fetch(`/api/leads/${lead.id}/conversa`, {method:'PUT',headers:{'Content-Type':'application/json',[csrf.headerName]:csrf.token},body:JSON.stringify({conversaId:Number(selecionar.value)})});
          if (!response.ok) throw Error();
          avisoVinculo.textContent = 'Conversa vinculada.'; await carregarResumo();
        } catch { avisoVinculo.textContent = 'Não foi possível vincular a conversa. Confira a sessão e tente novamente.'; }
        finally { vincular.disabled = !selecionar.value; }
      });
      fetch('/api/historico', {cache:'no-store'}).then(r => { if (!r.ok) throw Error(); return r.json(); }).then(conversas => {
        for (const conversa of conversas) { const option=element('option', `${conversa.clienteNome || 'Cliente'} · conversa #${conversa.id}`); option.value=conversa.id; selecionar.append(option); }
      }).catch(() => { avisoVinculo.textContent = 'Não foi possível carregar as conversas.'; });
      const excluir = exclusoes.botao({
        url: `${exclusoes.base}/leads/${lead.id}`,
        rotulo: `Excluir lead ${lead.nome || lead.contato}`,
        confirmar: `Excluir definitivamente o lead ${lead.nome || lead.contato}?`,
        sucesso: async () => { await load(); notice.textContent = 'Lead excluído.'; },
        erro: mensagem => { notice.textContent = mensagem; }
      });
      card.append(resumo, selecionar, vincular, excluir, avisoVinculo); carregarResumo();
      list.append(card);
    }
  }
  async function load() {
    refresh.disabled = true;
    list.setAttribute('aria-busy', 'true');
    notice.textContent = 'Carregando leads…';
    try {
      const response = await fetch('/api/leads', { cache: 'no-store' });
      if (response.status === 401) throw Error('Sua sessão expirou. Entre novamente.');
      if (response.status === 403) throw Error('Você não tem acesso aos leads.');
      if (!response.ok) throw Error('Não foi possível carregar os leads. Tente novamente.');
      const data = await response.json();
      if (!Array.isArray(data)) throw Error('Resposta inválida ao consultar os leads.');
      items = data;
      loaded = true;
      notice.textContent = `${items.length} lead(s) registrado(s).`;
      render();
    } catch (error) {
      notice.textContent = error.message || 'Não foi possível conectar. Tente novamente.';
    } finally {
      refresh.disabled = false;
      list.setAttribute('aria-busy', 'false');
    }
  }
  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (!form.reportValidity()) return;
    submit.disabled = true;
    formNotice.textContent = 'Registrando lead…';
    try {
      const tokenResponse = await fetch('/csrf-token', { cache: 'no-store' });
      if (!tokenResponse.ok) throw Error('Não foi possível preparar o cadastro. Entre novamente e tente outra vez.');
      const csrf = await tokenResponse.json();
      const values = new FormData(form);
      const response = await fetch('/api/leads', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
        body: JSON.stringify(Object.fromEntries(values))
      });
      if (response.status === 401) throw Error('Sua sessão expirou. Entre novamente.');
      if (response.status === 403) throw Error('Você não tem permissão ou sua sessão expirou. Entre novamente.');
      if (response.status === 409) throw Error('Já existe um lead com este contato e esta necessidade. Consulte a lista.');
      if (response.status === 400) {
        const data = await response.json().catch(() => ({}));
        throw Error(data.erro || 'Confira os dados informados e tente novamente.');
      }
      if (!response.ok) throw Error('Não foi possível registrar o lead. Tente novamente.');
      form.reset();
      formNotice.textContent = 'Lead registrado com sucesso.';
      await load();
    } catch (error) {
      formNotice.textContent = error.message || 'Não foi possível conectar. Tente novamente.';
    } finally {
      submit.disabled = false;
    }
  });
  function desenharClientes() {
    const busca = clientesBusca.value.trim().toLowerCase();
    const filtrados = clientes.filter(cliente => [cliente.nome, cliente.telefone, cliente.email]
      .some(valor => valor && valor.toLowerCase().includes(busca)) || !busca);
    clientesLista.replaceChildren();
    for (const cliente of filtrados) {
      const nome = cliente.nome || `Cliente #${cliente.id}`;
      const card = element('article', '', 'lead-card');
      const contato = [cliente.telefone, cliente.email].filter(Boolean).join(' · ');
      const verPlanos = element('button', 'Planos e serviços', 'button secondary');
      verPlanos.type = 'button';
      verPlanos.setAttribute('aria-label', `Planos e serviços de ${nome}`);
      verPlanos.addEventListener('click', () => abrirPlanos(cliente, nome, verPlanos));
      const acoes = element('div', '', 'acoes');
      acoes.append(verPlanos, exclusoes.botao({
        url: `${exclusoes.base}/clientes/${cliente.id}`,
        rotulo: `Excluir cliente ${nome}`,
        confirmar: `Excluir definitivamente o cadastro de ${nome}? Os planos e serviços encerrados deste cliente também serão excluídos.`,
        sucesso: async () => {
          clientes = clientes.filter(item => item.id !== cliente.id);
          desenharClientes();
          if (selecaoPlanos?.cliente.id === cliente.id) fecharPlanos();
          clientesAviso.textContent = 'Cliente excluído.';
        },
        erro: mensagem => { clientesAviso.textContent = mensagem; }
      }));
      card.append(element('h3', nome), element('p', contato, 'lead-contact'), acoes);
      clientesLista.append(card);
    }
    if (!filtrados.length) clientesLista.append(element('p', 'Nenhum cliente encontrado.', 'lead-empty'));
  }

  async function apiPlanos(clienteId, opcoes = {}) {
    const { caminho = '', ...configuracao } = opcoes;
    const resposta = await fetch(`/api/admin/clientes/${clienteId}/planos${caminho}`, { cache: 'no-store', ...configuracao });
    const dados = await resposta.json().catch(() => null);
    if (!resposta.ok) throw new Error(dados?.mensagem || `Não foi possível concluir a operação (erro ${resposta.status}).`);
    return dados;
  }

  async function tokenPlanos() {
    const resposta = await fetch('/csrf-token', { cache: 'no-store' });
    if (!resposta.ok) throw new Error('Não foi possível preparar a alteração. Atualize a página.');
    const csrf = await resposta.json();
    return { [csrf.headerName]: csrf.token };
  }

  async function encerrarPlano(selecao, plano, botao) {
    const confirmou = await window.confirmacaoPainel({
      titulo: 'Encerrar plano',
      mensagem: `Encerrar o plano «${plano.nome}» de ${selecao.cliente.nome}? Ele continuará no cadastro como encerrado.`,
      rotulo: 'Encerrar plano',
      perigo: true
    });
    if (!confirmou || selecao !== selecaoPlanos || !botao.isConnected) return;
    botao.disabled = true;
    planosAviso.textContent = 'Encerrando plano…';
    try {
      await apiPlanos(selecao.cliente.id, {
        caminho: `/${plano.id}/encerrar`,
        method: 'PATCH',
        headers: await tokenPlanos()
      });
      if (selecao !== selecaoPlanos) return;
      planosAviso.textContent = `Plano «${plano.nome}» encerrado.`;
      await carregarPlanos(selecao);
    } catch (erro) {
      if (selecao === selecaoPlanos) planosAviso.textContent = erro.message;
    } finally {
      botao.disabled = false;
    }
  }

  function dataPlano(data) {
    return data.split('-').reverse().join('/');
  }

  async function carregarPlanos(selecao) {
    const carregamento = ++selecao.carregamento;
    planosLista.replaceChildren(element('li', 'Carregando planos e serviços…'));
    try {
      const itens = await apiPlanos(selecao.cliente.id);
      if (selecao !== selecaoPlanos || carregamento !== selecao.carregamento) return;
      planosLista.replaceChildren();
      for (const item of itens) {
        const linha = element('li', '');
        const tipo = item.tipo === 'PLANO' ? 'Plano' : 'Serviço';
        const periodo = item.fim ? `${dataPlano(item.inicio)} a ${dataPlano(item.fim)}` : `Desde ${dataPlano(item.inicio)}`;
        linha.append(element('strong', item.nome), element('p', `${tipo} · ${situacoesPlano[item.situacao]} · ${periodo}`));
        if (item.detalhe) linha.append(element('p', item.detalhe));
        if (item.tipo === 'PLANO' && item.situacao === 'ATIVO' && item.id != null) {
          const botao = element('button', 'Encerrar plano', 'button secondary encerrar-plano');
          botao.type = 'button';
          botao.setAttribute('aria-label', `Encerrar plano ${item.nome}`);
          botao.addEventListener('click', () => encerrarPlano(selecao, item, botao));
          linha.append(botao);
        }
        planosLista.append(linha);
      }
      if (!itens.length) planosLista.append(element('li', 'Nenhum plano ou serviço cadastrado.'));
    } catch (erro) {
      if (selecao === selecaoPlanos && carregamento === selecao.carregamento) {
        planosLista.replaceChildren(element('li', erro.message));
      }
    }
  }

  function abrirPlanos(cliente, nome, origem) {
    const selecao = { cliente, origem, carregamento: 0 };
    selecaoPlanos = selecao;
    planosForm.reset();
    planosClienteNome.textContent = `${nome} · Dados de demonstração`;
    planosCampos.disabled = !cliente.telefone;
    planosAviso.textContent = cliente.telefone ? '' : 'O cliente precisa ter um telefone cadastrado para receber um plano.';
    planosPainel.hidden = false;
    planosTitulo.focus();
    carregarPlanos(selecao);
  }

  function fecharPlanos() {
    const origem = selecaoPlanos?.origem;
    selecaoPlanos = null;
    planosPainel.hidden = true;
    (origem?.isConnected ? origem : clientesBusca).focus();
  }

  planosFechar.addEventListener('click', fecharPlanos);
  planosForm.addEventListener('submit', async evento => {
    evento.preventDefault();
    const selecao = selecaoPlanos;
    if (!selecao?.cliente.telefone || planosCampos.disabled) return;
    const dados = Object.fromEntries(new FormData(planosForm));
    if (dados.fim && dados.fim < dados.inicio) {
      planosAviso.textContent = 'A data de fim deve ser igual ou posterior ao início.';
      planosForm.elements.fim.focus();
      return;
    }
    dados.fim ||= null;
    planosCampos.disabled = true;
    planosAviso.textContent = 'Salvando…';
    try {
      await apiPlanos(selecao.cliente.id, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', ...await tokenPlanos() },
        body: JSON.stringify(dados)
      });
      if (selecao !== selecaoPlanos) return;
      planosForm.reset();
      planosAviso.textContent = 'Cadastro concluído. O cliente pode consultar em «Meus planos» no Telegram.';
      await carregarPlanos(selecao);
    } catch (erro) {
      if (selecao === selecaoPlanos) planosAviso.textContent = erro.message;
    } finally {
      if (selecao === selecaoPlanos) planosCampos.disabled = false;
    }
  });

  async function carregarClientes() {
    if (!await exclusoes.acesso) return;
    clientesPainel.hidden = false;
    clientesAviso.textContent = 'Carregando clientes…';
    try {
      const resposta = await fetch(`${exclusoes.base}/clientes`, { cache: 'no-store' });
      if (!resposta.ok) throw new Error('Não foi possível carregar os clientes.');
      clientes = await resposta.json();
      desenharClientes();
      clientesAviso.textContent = '';
    } catch (erro) {
      clientesAviso.textContent = erro.message;
    }
  }

  refresh.addEventListener('click', () => { load(); carregarClientes(); });
  search.addEventListener('input', render);
  clientesBusca.addEventListener('input', desenharClientes);
  function open() {
    if (location.hash !== '#leads') return;
    if (!loaded) load();
    carregarClientes();
  }
  window.addEventListener('hashchange', open);
  open();
})();
