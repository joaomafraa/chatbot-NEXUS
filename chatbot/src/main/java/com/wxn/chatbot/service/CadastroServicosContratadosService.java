package com.wxn.chatbot.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wxn.chatbot.model.ServicoContratado;
import com.wxn.chatbot.model.ServicoContratado.Situacao;
import com.wxn.chatbot.model.ServicoContratado.Tipo;
import com.wxn.chatbot.repository.ClienteRepository;
import com.wxn.chatbot.repository.ServicoContratadoRepository;
import com.wxn.chatbot.service.ConsultaServicosContratadosService.Item;

@Service
public class CadastroServicosContratadosService {
    private static final ZoneId FUSO_ENCERRAMENTO = ZoneId.of("America/Sao_Paulo");
    private final ClienteRepository clientes;
    private final ServicoContratadoRepository servicos;

    public CadastroServicosContratadosService(ClienteRepository clientes, ServicoContratadoRepository servicos) {
        this.clientes = clientes;
        this.servicos = servicos;
    }

    public record Cadastro(Tipo tipo, String nome, String detalhe, Situacao situacao, LocalDate inicio, LocalDate fim) { }

    @Transactional(readOnly = true)
    public List<Item> listar(long empresaId, long clienteId) {
        clientes.findByIdAndEmpresaId(clienteId, empresaId).orElseThrow(CadastroServicosContratadosService::clienteAusente);
        return servicos.doCliente(empresaId, clienteId).stream().map(Item::de).toList();
    }

    @Transactional
    public Item cadastrar(long empresaId, long clienteId, Cadastro dados) {
        if (dados == null || dados.tipo() == null || dados.situacao() == null || dados.inicio() == null) {
            throw new IllegalArgumentException("Informe o tipo, a situação e a data de início.");
        }
        var cliente = clientes.bloquearNaEmpresa(clienteId, empresaId)
                .orElseThrow(CadastroServicosContratadosService::clienteAusente);
        if (cliente.getNumeroTelefone() == null) {
            throw new IllegalStateException("O cliente precisa ter um telefone cadastrado.");
        }
        var servico = new ServicoContratado(cliente, dados.tipo(), dados.nome(), dados.detalhe(),
                dados.situacao(), dados.inicio(), dados.fim());
        return Item.de(servicos.save(servico));
    }

    @Transactional
    public Item encerrarPlano(long empresaId, long clienteId, long planoId) {
        var plano = servicos.findByIdAndEmpresaIdAndClienteId(planoId, empresaId, clienteId)
                .orElseThrow(() -> new NoSuchElementException("Plano não encontrado para este cliente."));
        plano.encerrarPlano(LocalDate.now(FUSO_ENCERRAMENTO));
        return Item.de(plano);
    }

    private static NoSuchElementException clienteAusente() {
        return new NoSuchElementException("Cliente não encontrado.");
    }
}
