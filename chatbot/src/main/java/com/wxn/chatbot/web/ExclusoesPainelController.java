package com.wxn.chatbot.web;

import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.wxn.chatbot.security.ContextoAcesso;

@RestController
@RequestMapping("/api/admin/exclusoes")
public class ExclusoesPainelController {
    private final JdbcTemplate banco;
    private final ContextoAcesso acesso;

    public ExclusoesPainelController(JdbcTemplate banco, ContextoAcesso acesso) {
        this.banco = banco;
        this.acesso = acesso;
    }

    @GetMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verificarAcesso() {
        acesso.exigirAdministrador();
    }

    @GetMapping("/clientes")
    public List<ClienteResumo> clientes() {
        return banco.query("""
                select id, nome, numero_telefone as telefone, email
                from clientes where empresa_id = ? order by nome, id
                """, (linha, indice) -> new ClienteResumo(linha.getLong("id"), linha.getString("nome"),
                        linha.getString("telefone"), linha.getString("email")), empresaAdministrada());
    }

    public record ClienteResumo(long id, String nome, String telefone, String email) { }

    @DeleteMapping("/clientes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void excluirCliente(@PathVariable long id) {
        long empresa = empresaAdministrada();
        bloquear("clientes", id, empresa);
        verificarSemVinculo("select id from conversas where cliente_id = ?", id,
                "Exclua primeiro as conversas vinculadas a este cliente.");
        verificarSemVinculo("select id from servicos_contratados where cliente_id = ? and situacao <> 'ENCERRADO'", id,
                "Este cliente ainda tem planos ou serviços ativos ou suspensos.");
        banco.update("""
                delete from servicos_contratados
                where cliente_id = ? and empresa_id = ? and situacao = 'ENCERRADO'
                """, id, empresa);
        banco.update("delete from desafios_cliente where cliente_id = ?", id);
        banco.update("delete from emails_confiaveis_cliente where cliente_id = ?", id);
        banco.update("delete from clientes where id = ? and empresa_id = ?", id, empresa);
    }

    @DeleteMapping("/leads/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void excluirLead(@PathVariable long id) {
        long empresa = empresaAdministrada();
        bloquear("leads", id, empresa);
        banco.update("delete from lead_conversas where lead_id = ?", id);
        banco.update("delete from leads where id = ? and empresa_id = ?", id, empresa);
    }

    @DeleteMapping("/solicitacoes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void excluirSolicitacao(@PathVariable long id) {
        long empresa = empresaAdministrada();
        bloquear("tickets", id, empresa);
        verificarSemVinculo("select id from tickets where id = ? and status = 'EM_ATENDIMENTO'", id,
                "Conclua a solicitação em atendimento antes de excluir.");
        banco.update("delete from notificacoes_chamados where ticket_id = ?", id);
        banco.update("delete from preferencias_agendamento where ticket_id = ?", id);
        banco.update("delete from pedidos_orcamento where ticket_id = ?", id);
        banco.update("delete from operacoes_solicitacao where ticket_id = ?", id);
        banco.update("delete from tickets where id = ? and empresa_id = ?", id, empresa);
    }

    @DeleteMapping("/conversas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void excluirConversa(@PathVariable long id) {
        var administrador = acesso.atendenteAtual();
        acesso.exigirAdministrador();
        long empresa = administrador.getEmpresa().getId();
        bloquear("conversas", id, empresa);
        if (banco.queryForList("""
                select c.id from conversas c join conversas_arquivadas a on a.conversa_id = c.id
                where c.id = ? and a.atendente_id = ?
                """, id, administrador.getId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Arquive a conversa antes de excluir.");
        }
        if (banco.queryForList("""
                select c.id from conversas c
                join clientes cl on cl.id = c.cliente_id join chatbots b on b.id = c.chatbot_id
                where c.id = ? and (
                    c.status = 'ENCERRADA'
                    or (
                        ((c.id = 900000001 and cl.email = 'marina.exemplo@example.com' and b.nome = 'Assistente de exemplo')
                         or (c.id between 900000010 and 900000013 and cl.email like '%.demo@example.com'
                             and b.nome = concat('Assistente de demonstracao ', cast(c.id as varchar))))
                        and not exists (select 1 from telegram_contatos t where t.conversa_id = c.id)
                        and not exists (select 1 from telegram_atualizacoes a where a.conversa_id = c.id)
                        and not exists (select 1 from telegram_envios_atendente e where e.conversa_id = c.id)
                    ))
                """, id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Encerre o atendimento antes de excluir a conversa.");
        }
        verificarSemVinculo("select id from tickets where conversa_origem_id = ?", id,
                "Exclua primeiro as solicitações associadas à conversa.");
        verificarSemVinculo("""
                select a.conversa_id from telegram_atualizacoes a join telegram_envios e
                  on e.empresa_id = a.empresa_id and e.atualizacao_id = a.atualizacao_id
                where a.conversa_id = ? and e.status <> 'ENVIADO'
                """, id, "Resolva os envios pendentes do Telegram antes de excluir.");
        verificarSemVinculo("select id from telegram_envios_atendente where conversa_id = ? and status <> 'ENVIADO'",
                id, "Resolva os envios pendentes do atendente antes de excluir.");
        banco.update("""
                insert into telegram_atualizacoes_excluidas (empresa_id, atualizacao_id)
                select empresa_id, atualizacao_id from telegram_atualizacoes where conversa_id = ?
                """, id);
        banco.update("""
                delete from telegram_envios where exists (
                    select 1 from telegram_atualizacoes a where a.conversa_id = ?
                    and a.empresa_id = telegram_envios.empresa_id and a.atualizacao_id = telegram_envios.atualizacao_id)
                """, id);
        banco.update("""
                delete from telegram_revisoes_envio where envio_id in
                    (select id from telegram_envios_atendente where conversa_id = ?)
                """, id);
        for (String tabela : List.of("telegram_envios_atendente", "telegram_atualizacoes", "telegram_contatos",
                "telegram_abertura_chamado", "telegram_pedido_agendamento", "telegram_pedido_orcamento",
                "desafios_cliente", "fontes_resposta", "lead_conversas", "conversas_arquivadas", "mensagens")) {
            banco.update("delete from " + tabela + " where conversa_id = ?", id);
        }
        banco.update("delete from conversas where id = ? and empresa_id = ?", id, empresa);
    }

    private long empresaAdministrada() {
        acesso.exigirAdministrador();
        return acesso.empresaIdAtual();
    }

    private void bloquear(String tabela, long id, long empresa) {
        if (banco.queryForList("select id from " + tabela + " where id = ? and empresa_id = ? for update",
                id, empresa).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro não encontrado.");
        }
    }

    private void verificarSemVinculo(String consulta, long id, String mensagem) {
        if (!banco.queryForList(consulta, id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, mensagem);
        }
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> responderErro(ResponseStatusException erro) {
        return ResponseEntity.status(erro.getStatusCode()).body(Map.of("mensagem", erro.getReason()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> responderVinculo() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("mensagem",
                "O registro ainda está vinculado a outros dados. Atualize a lista e tente novamente."));
    }
}
