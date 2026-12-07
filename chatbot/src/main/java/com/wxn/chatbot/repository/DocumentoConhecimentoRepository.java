package com.wxn.chatbot.repository;

import com.wxn.chatbot.model.DocumentoConhecimento;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentoConhecimentoRepository extends JpaRepository<DocumentoConhecimento, Long> {
    List<DocumentoConhecimento> findByEmpresaIdOrderByIdDesc(Long empresaId);
    List<DocumentoConhecimento> findByEmpresaIdAndAtivoTrueOrderByIdDesc(Long empresaId);
    Optional<DocumentoConhecimento> findByIdAndEmpresaId(Long id, Long empresaId);
    boolean existsByIdAndEmpresaIdAndVersaoAndAtivoTrue(Long id, Long empresaId, int versao);

    @Modifying
    @Query("delete from DocumentoConhecimento d where d.id = :id and d.empresa.id = :empresaId")
    int excluirDaEmpresa(@Param("id") Long id, @Param("empresaId") Long empresaId);
}
