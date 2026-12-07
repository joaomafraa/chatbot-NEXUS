package com.wxn.chatbot.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wxn.chatbot.model.Atendente;
import com.wxn.chatbot.model.Atendente.PerfilAcesso;

import jakarta.persistence.LockModeType;

public interface AtendenteRepository extends JpaRepository<Atendente, Long> {

    List<Atendente> findByEmpresaIdOrderByNomeAscIdAsc(Long empresaId);

    List<Atendente> findByEmpresaIdAndAtivoOrderByNomeAscIdAsc(Long empresaId, boolean ativo);

    Optional<Atendente> findByIdAndEmpresaId(Long id, Long empresaId);

    List<Atendente> findByEmpresaIdAndIdIn(Long empresaId, Collection<Long> ids);

    boolean existsByEmpresaIdAndEmail(Long empresaId, String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Atendente> findByEmpresaIdAndEmail(Long empresaId, String email);

    @Modifying
    @Query("delete from CredencialAtendente c where c.atendenteId = :id")
    void removerCredencial(@Param("id") Long id);

    @Query("select (count(c) > 0) from Conversa c where c.responsavel.id = :id and c.status = com.wxn.chatbot.model.Conversa.Status.EM_ATENDIMENTO_HUMANO")
    boolean possuiConversasEmAtendimento(@Param("id") Long id);

    @Query("select (count(t) > 0) from Ticket t where t.responsavel.id = :id and t.status = com.wxn.chatbot.model.Ticket.StatusTicket.EM_ATENDIMENTO")
    boolean possuiTicketsEmAtendimento(@Param("id") Long id);

    @Modifying
    @Query(value = """
            update conversas set status = 'ENCERRADA', data_encerramento = current_timestamp
            where empresa_id = :empresa and responsavel_id = :id and status = 'EM_ATENDIMENTO_HUMANO'
              and exists (select 1 from clientes c, chatbots b
                  where c.id = conversas.cliente_id and b.id = conversas.chatbot_id
                    and ((conversas.id = 900000001 and c.email = 'marina.exemplo@example.com'
                          and b.nome = 'Assistente de exemplo')
                      or (conversas.id = 900000012 and c.email = 'carla.demo@example.com'
                          and b.nome = 'Assistente de demonstracao 900000012')))
              and not exists (select 1 from tickets t where t.conversa_origem_id = conversas.id)
              and not exists (select 1 from telegram_atualizacoes a where a.conversa_id = conversas.id)
              and not exists (select 1 from telegram_contatos t where t.conversa_id = conversas.id)
            """, nativeQuery = true)
    int encerrarConversasDeExemplo(@Param("id") Long id, @Param("empresa") Long empresa);

    // Projecao escalar: descobre o tenant confiavel sem anexar uma entidade
    // potencialmente desatualizada ao contexto de persistencia antes dos locks.
    @Query("""
            select a.empresa.id from Atendente a
             where a.id = :id and a.ativo = true and a.perfil = :perfil
            """)
    Optional<Long> buscarEmpresaIdComPerfil(
            @Param("id") Long id, @Param("perfil") PerfilAcesso perfil);

    // Bloqueia somente uma linha da empresa informada. O filtro de empresa faz
    // parte da consulta para que nem a leitura com lock alcance outro tenant.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Atendente a where a.id = :id and a.empresa.id = :empresaId")
    Optional<Atendente> buscarParaAtualizar(
            @Param("id") Long id, @Param("empresaId") Long empresaId);

    @Query(value = "select nextval('atendentes_id_seq')", nativeQuery = true)
    Long proximoId();
}
