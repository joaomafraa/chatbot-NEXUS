package com.wxn.chatbot.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wxn.chatbot.model.Cliente;

import jakarta.persistence.LockModeType;

/**
 * Acesso aos clientes, sempre filtrado por empresa nas buscas por telefone.
 * O telefone recebido deve estar normalizado com Cliente.normalizarTelefone.
 */
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByEmpresaIdAndNumeroTelefone(Long empresaId, String numeroTelefone);

    boolean existsByEmpresaIdAndNumeroTelefone(Long empresaId, String numeroTelefone);

    Optional<Cliente> findByIdAndEmpresaId(Long id, Long empresaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cliente c where c.id = :id and c.empresa.id = :empresaId")
    Optional<Cliente> bloquearNaEmpresa(@Param("id") Long id, @Param("empresaId") Long empresaId);

    @Query(value = "select nextval('clientes_id_seq')", nativeQuery = true)
    Long proximoId();
}
