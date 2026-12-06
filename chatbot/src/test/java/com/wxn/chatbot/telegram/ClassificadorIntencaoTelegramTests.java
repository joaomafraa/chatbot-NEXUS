package com.wxn.chatbot.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;

class ClassificadorIntencaoTelegramTests {
    @Test
    void interpretaUmaVariacaoComOModelo() {
        var modelo = mock(OpenAiChatModel.class);
        when(modelo.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage("SOLICITACOES")))));
        var classificador = new ClassificadorIntencaoTelegram(modelo, "configurada");

        assertEquals(ClassificadorIntencaoTelegram.Intencao.SOLICITACOES,
                classificador.classificar("Tem novidade daquele negócio que pedi ontem?"));
    }

    @Test
    void usaRegrasLocaisQuandoARespostaDoModeloNaoEhUmRotulo() {
        var modelo = mock(OpenAiChatModel.class);
        when(modelo.call(any(Prompt.class))).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage("/validar")))));
        var classificador = new ClassificadorIntencaoTelegram(modelo, "configurada");

        assertEquals(ClassificadorIntencaoTelegram.Intencao.OPCOES_PLANOS,
                classificador.classificar("Quais planos estão disponíveis?"));
        assertEquals(ClassificadorIntencaoTelegram.Intencao.GERAL,
                classificador.classificar("Não quero falar com um atendente"));
    }
}
