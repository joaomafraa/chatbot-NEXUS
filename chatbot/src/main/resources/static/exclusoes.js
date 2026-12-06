(() => {
  const base = '/api/admin/exclusoes';
  const acesso = fetch(base, { cache: 'no-store' }).then(resposta => resposta.ok).catch(() => false);

  function botao({ url, rotulo, confirmar, sucesso, erro, pessoal = false }) {
    const acao = document.createElement('button');
    acao.type = 'button';
    acao.className = 'botao-lixeira';
    acao.title = rotulo;
    acao.setAttribute('aria-label', rotulo);
    acao.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true"><path d="M4 7h16M10 4h4M6 7l1 13h10l1-13M10 11v5M14 11v5"/></svg>';
    if (!pessoal) {
      acao.hidden = true;
      acesso.then(permitido => { acao.hidden = !permitido; });
    }
    acao.addEventListener('click', async () => {
      if (!window.confirm(confirmar)) return;
      acao.disabled = true;
      try {
        const token = await fetch('/csrf-token', { cache: 'no-store' });
        if (!token.ok) throw new Error('Atualize a página para continuar.');
        const csrf = await token.json();
        const resposta = await fetch(url, { method: 'DELETE', headers: { [csrf.headerName]: csrf.token } });
        if (!resposta.ok) {
          const dados = await resposta.json().catch(() => ({}));
          throw new Error(dados.mensagem || `Não foi possível excluir (erro ${resposta.status}).`);
        }
        await sucesso();
      } catch (falha) {
        erro(falha.message);
      } finally {
        acao.disabled = false;
      }
    });
    return acao;
  }

  window.exclusoesPainel = { acesso, base, botao };
})();
