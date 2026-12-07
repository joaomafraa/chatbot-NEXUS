package com.wxn.chatbot.web;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.wxn.chatbot.security.ContextoAcesso;
import com.wxn.chatbot.service.CadastroServicosContratadosService;
import com.wxn.chatbot.service.CadastroServicosContratadosService.Cadastro;
import com.wxn.chatbot.service.ConsultaServicosContratadosService.Item;

@RestController
@RequestMapping("/api/admin/clientes/{clienteId}/planos")
public class PlanosClientesController {
    private final CadastroServicosContratadosService cadastro;
    private final ContextoAcesso acesso;

    public PlanosClientesController(CadastroServicosContratadosService cadastro, ContextoAcesso acesso) {
        this.cadastro = cadastro;
        this.acesso = acesso;
    }

    @GetMapping
    public List<Item> listar(@PathVariable long clienteId) {
        return cadastro.listar(empresaAdministrada(), clienteId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Item cadastrar(@PathVariable long clienteId, @RequestBody Cadastro dados) {
        return cadastro.cadastrar(empresaAdministrada(), clienteId, dados);
    }

    @PatchMapping("/{planoId}/encerrar")
    public Item encerrar(@PathVariable long clienteId, @PathVariable long planoId) {
        return cadastro.encerrarPlano(empresaAdministrada(), clienteId, planoId);
    }

    private long empresaAdministrada() {
        acesso.exigirAdministrador();
        return acesso.empresaIdAtual();
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> naoEncontrado(NoSuchElementException erro) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("mensagem", erro.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> conflito(IllegalStateException erro) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("mensagem", erro.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalido(IllegalArgumentException erro) {
        return ResponseEntity.badRequest().body(Map.of("mensagem", erro.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> formatoInvalido() {
        return ResponseEntity.badRequest().body(Map.of("mensagem", "Confira o tipo, a situação e as datas."));
    }
}
