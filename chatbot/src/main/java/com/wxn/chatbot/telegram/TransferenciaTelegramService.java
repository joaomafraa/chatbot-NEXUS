package com.wxn.chatbot.telegram;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.wxn.chatbot.model.Conversa;
import com.wxn.chatbot.model.Mensagem;
import com.wxn.chatbot.repository.ConversaRepository;
import com.wxn.chatbot.service.DisponibilidadeAtendimentoService;
import java.time.Instant;

@Service
public class TransferenciaTelegramService {
    static final String CONFIRMACAO = "Sua conversa foi encaminhada para atendimento humano. Aguarde um atendente.";
    private static final String PERGUNTA_ENCERRAMENTO = "Posso encerrar esta conversa ou você ainda precisa de ajuda?";
    record RespostaEncerramento(String texto, TelegramCliente.Teclado teclado) { }
    private final ConversaRepository conversas;
    private final DisponibilidadeAtendimentoService disponibilidade;
    private final FilaEnvioTelegramService fila;
    private final RegistrarMensagemTelegramService registro;
    public TransferenciaTelegramService(ConversaRepository conversas, DisponibilidadeAtendimentoService disponibilidade,
            FilaEnvioTelegramService fila, RegistrarMensagemTelegramService registro) {
        this.conversas = conversas;
        this.disponibilidade = disponibilidade;
        this.fila = fila;
        this.registro = registro;
    }
    @Transactional
    RespostaEncerramento pedirConfirmacaoEncerramento(Long empresaId, Long conversaId, MensagemTelegram mensagem) {
        Conversa conversa = conversas.buscarParaAtualizar(conversaId, empresaId).orElseThrow();
        if (conversa.getStatus() == Conversa.Status.EM_ATENDIMENTO_AUTOMATICO) {
            return prepararEncerramento(conversa, mensagem, PERGUNTA_ENCERRAMENTO,
                    TelegramCliente.Teclado.CONFIRMAR_ENCERRAMENTO, false);
        }
        return prepararEncerramento(conversa, mensagem,
                "Seu atendimento está com a equipe ou na fila. A equipe pode encerrar pelo painel.",
                TelegramCliente.Teclado.NENHUM, false);
    }

    @Transactional
    RespostaEncerramento decidirEncerramento(Long empresaId, Long conversaId, MensagemTelegram mensagem, boolean encerrar) {
        if (!registro.registrarDecisaoEncerramento(empresaId, conversaId, mensagem)) return null;
        Conversa conversa = conversas.buscarParaAtualizar(conversaId, empresaId).orElseThrow();
        var mensagens = conversa.getMensagens();
        Mensagem anterior = mensagens.size() >= 2 ? mensagens.get(mensagens.size() - 2) : null;
        boolean pendente = conversa.getStatus() == Conversa.Status.EM_ATENDIMENTO_AUTOMATICO
                && ehPerguntaEncerramento(anterior)
                && mensagem.texto().equals(mensagens.getLast().getConteudo());
        if (!pendente) {
            return prepararEncerramento(conversa, mensagem, "Não há um encerramento pendente para esta conversa.",
                    TelegramCliente.Teclado.NENHUM, false);
        }
        if (encerrar) {
            return prepararEncerramento(conversa, mensagem,
                    "Conversa encerrada. Se precisar de ajuda novamente, é só enviar outra mensagem.",
                    TelegramCliente.Teclado.REMOVER, true);
        }
        return prepararEncerramento(conversa, mensagem, "Claro, vamos continuar. Como posso ajudar?",
                TelegramCliente.Teclado.MENU, false);
    }

    @Transactional(readOnly = true)
    boolean encerramentoPendente(Long empresaId, Long conversaId) {
        return conversas.findByIdAndEmpresaId(conversaId, empresaId)
                .filter(c -> c.getStatus() == Conversa.Status.EM_ATENDIMENTO_AUTOMATICO)
                .map(c -> c.getMensagens())
                .filter(mensagens -> !mensagens.isEmpty())
                .map(mensagens -> ehPerguntaEncerramento(mensagens.getLast()))
                .orElse(false);
    }

    private static boolean ehPerguntaEncerramento(Mensagem mensagem) {
        return mensagem != null && mensagem.getRemetente() == Mensagem.TipoRemetente.CHATBOT
                && PERGUNTA_ENCERRAMENTO.equals(mensagem.getConteudo());
    }

    private RespostaEncerramento prepararEncerramento(Conversa conversa, MensagemTelegram mensagem, String texto,
            TelegramCliente.Teclado teclado, boolean encerrar) {
        if (conversa.getStatus() == Conversa.Status.EM_ATENDIMENTO_AUTOMATICO) {
            long id = Math.addExact(conversa.getMensagens().stream().mapToLong(Mensagem::getId).max().orElse(0), 1);
            conversa.adicionarMensagem(id, texto, Mensagem.TipoRemetente.CHATBOT);
            if (encerrar) conversa.encerrar();
        }
        fila.preparar(conversa.getEmpresa().getId(), mensagem.atualizacaoId(), mensagem.chatId(), texto);
        return new RespostaEncerramento(texto, teclado);
    }

    @Transactional
    public String solicitar(Long empresaId, Long conversaId) {
        Conversa conversa = conversas.buscarParaAtualizar(conversaId, empresaId).orElseThrow();
        String resposta = conversa.getStatus() == Conversa.Status.EM_ATENDIMENTO_HUMANO ? CONFIRMACAO
                : disponibilidade.mensagemSolicitacaoHumana(empresaId, Instant.now()).orElse(CONFIRMACAO);
        if (conversa.getStatus() == Conversa.Status.EM_ATENDIMENTO_AUTOMATICO) {
            long id = Math.addExact(conversa.getMensagens().stream().mapToLong(Mensagem::getId).max().orElse(0), 1);
            conversa.adicionarMensagem(id, resposta, Mensagem.TipoRemetente.CHATBOT);
            conversa.solicitarAtendimentoHumano();
        }
        if (conversa.getStatus() == Conversa.Status.AGUARDANDO_ATENDENTE || conversa.getStatus() == Conversa.Status.EM_ATENDIMENTO_HUMANO)
            return resposta;
        throw new IllegalStateException("Conversa encerrada.");
    }
}
