package com.wxn.chatbot.telegram;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
class ProcessarMensagemTelegramServiceTests {
 @Test void classificacaoHumanaSoTransfereDepoisDaConfirmacao() {
  var identificacao = mock(IdentificacaoTelegramService.class);
  var registro = mock(RegistrarMensagemTelegramService.class);
  var resposta = mock(RespostaTelegramService.class);
  var fila = mock(FilaEnvioTelegramService.class);
  var telegram = mock(TelegramCliente.class);
  var transferencia = mock(TransferenciaTelegramService.class);
  var classificador = mock(ClassificadorIntencaoTelegram.class);
  var pedido = new MensagemTelegram(22, 30, 30, "Ana", "Vocês têm alguém disponível?");
  var confirmacao = new MensagemTelegram(23, 30, 30, "Ana", "Falar com atendente");
  when(identificacao.obterConversa(1L, 2L, 30, "Ana")).thenReturn(3L);
  when(registro.registrar(eq(1L), eq(2L), any(MensagemTelegram.class))).thenReturn(true);
  when(resposta.respostaExistenteOuPendente(1L, 3L)).thenReturn("");
  when(classificador.classificar(pedido.texto())).thenReturn(ClassificadorIntencaoTelegram.Intencao.ATENDENTE);
  when(transferencia.solicitar(1L, 3L)).thenReturn("Solicitação recebida.");
  when(fila.marcarIncerteza(eq(1L), anyLong())).thenReturn(true);
  when(fila.marcarEnviado(eq(1L), anyLong())).thenReturn(true);
  var service = new ProcessarMensagemTelegramService(identificacao, registro, resposta, fila, telegram,
          transferencia, mock(com.wxn.chatbot.security.ValidacaoClienteService.class),
          mock(CadastroTelegramService.class), null, null, null, null, null, classificador);

  assertTrue(service.processar(1, 2, pedido));
  verify(telegram).enviarMensagem(eq(30L), contains("para confirmar"), eq(TelegramCliente.Teclado.CONFIRMAR_ATENDENTE));
  verifyNoInteractions(transferencia);

  assertTrue(service.processar(1, 2, confirmacao));
  verify(transferencia).solicitar(1L, 3L);
 }
 @Test void linguagemNaturalIniciaOrcamentoMasPreservaUmaEtapaEmAndamento() {
  var identificacao = mock(IdentificacaoTelegramService.class);
  var registro = mock(RegistrarMensagemTelegramService.class);
  var resposta = mock(RespostaTelegramService.class);
  var fila = mock(FilaEnvioTelegramService.class);
  var telegram = mock(TelegramCliente.class);
  var orcamento = mock(OrcamentoTelegramService.class);
  var classificador = spy(new ClassificadorIntencaoTelegram(null, ""));
  var pedido = new MensagemTelegram(20, 30, 30, "Ana", "Queria uma cotação para minha empresa");
  var comando = new MensagemTelegram(20, 30, 30, "Ana", "/orcamento");
  var detalhe = new MensagemTelegram(21, 30, 30, "Ana", "Treinamento para minha equipe");
  when(identificacao.obterConversa(1L, 2L, 30, "Ana")).thenReturn(3L);
  when(registro.registrar(eq(1L), eq(2L), any(MensagemTelegram.class))).thenReturn(true);
  when(resposta.respostaExistenteOuPendente(1L, 3L)).thenReturn("");
  when(orcamento.atender(1, 3, comando)).thenReturn(java.util.Optional.of("Descreva o que você precisa."));
  when(orcamento.atender(1, 3, detalhe)).thenReturn(java.util.Optional.of("Informe seu contato."));
  when(fila.marcarIncerteza(eq(1L), anyLong())).thenReturn(true);
  when(fila.marcarEnviado(eq(1L), anyLong())).thenReturn(true);
  var service = new ProcessarMensagemTelegramService(identificacao, registro, resposta, fila, telegram,
          mock(TransferenciaTelegramService.class), mock(com.wxn.chatbot.security.ValidacaoClienteService.class),
          mock(CadastroTelegramService.class), null, null, null, null, orcamento, classificador);

  assertTrue(service.processar(1, 2, pedido));
  assertTrue(service.processar(1, 2, detalhe));

  verify(registro).registrar(1L, 2L, pedido);
  verify(telegram).enviarMensagem(30, "Descreva o que você precisa.");
  verify(telegram).enviarMensagem(30, "Informe seu contato.");
  verify(classificador).classificar(pedido.texto());
  verifyNoMoreInteractions(classificador);
  verify(resposta, never()).gerar(anyLong(), anyLong());
 }
 @Test void menuOfereceOpcoesSemAvancarCadastroOuChamarIa() {
  var i=mock(IdentificacaoTelegramService.class); var r=mock(RegistrarMensagemTelegramService.class); var ia=mock(RespostaTelegramService.class); var f=mock(FilaEnvioTelegramService.class); var t=mock(TelegramCliente.class); var cadastro=mock(CadastroTelegramService.class);
  var m=new MensagemTelegram(15,20,20,"Ana","/menu"); when(i.obterConversa(1L,2L,20,"Ana")).thenReturn(3L); when(r.registrar(1L,2L,m)).thenReturn(true);
  when(f.marcarIncerteza(1,15)).thenReturn(true); when(f.marcarEnviado(1,15)).thenReturn(true);
  assertTrue(new ProcessarMensagemTelegramService(i,r,ia,f,t,mock(TransferenciaTelegramService.class),mock(com.wxn.chatbot.security.ValidacaoClienteService.class),cadastro).processar(1,2,m));
  verify(t).enviarMensagem(eq(20L),contains("fale com um atendente"),eq(TelegramCliente.Teclado.MENU));
  verifyNoInteractions(cadastro,ia);
 }
 @Test void enviaRespostaESinalizaFalha() {
  var i=mock(IdentificacaoTelegramService.class); var r=mock(RegistrarMensagemTelegramService.class); var ia=mock(RespostaTelegramService.class); var f=mock(FilaEnvioTelegramService.class); var t=mock(TelegramCliente.class);
  var m=new MensagemTelegram(10,20,20,"Ana","Qual o prazo de entrega?"); when(i.obterConversa(1L,2L,20,"Ana")).thenReturn(3L); when(r.registrar(1L,2L,m)).thenReturn(true); when(ia.respostaExistenteOuPendente(1L,3L)).thenReturn(""); when(ia.gerar(1L,3L)).thenReturn("Olá"); when(f.marcarIncerteza(1,10)).thenReturn(true); when(f.marcarEnviado(1,10)).thenReturn(true);
  var service=new ProcessarMensagemTelegramService(i,r,ia,f,t,mock(TransferenciaTelegramService.class),mock(com.wxn.chatbot.security.ValidacaoClienteService.class),mock(CadastroTelegramService.class)); assertTrue(service.processar(1,2,m)); verify(t).enviarMensagem(20,"Olá"); verify(f).marcarEnviado(1,10);
  doThrow(new IllegalStateException()).when(t).enviarMensagem(20,"Olá"); assertThrows(FalhaEtapaTelegramException.class,()->service.processar(1,2,m)); verify(f,times(2)).marcarIncerteza(1,10);
 }
 @Test void naoRepeteEnvioIncerto() {
  var i=mock(IdentificacaoTelegramService.class); var r=mock(RegistrarMensagemTelegramService.class); var ia=mock(RespostaTelegramService.class); var f=mock(FilaEnvioTelegramService.class); var t=mock(TelegramCliente.class);
  var m=new MensagemTelegram(10,20,20,"Ana","Oi"); when(i.obterConversa(1L,2L,20,"Ana")).thenReturn(3L); when(f.status(1,10)).thenReturn("INCERTO");
  assertFalse(new ProcessarMensagemTelegramService(i,r,ia,f,t,mock(TransferenciaTelegramService.class),mock(com.wxn.chatbot.security.ValidacaoClienteService.class),mock(CadastroTelegramService.class)).processar(1,2,m)); verifyNoInteractions(ia,t);
 }
 @Test void codigoNaoEntraNoHistoricoNemNoLlm() {
  var i=mock(IdentificacaoTelegramService.class); var r=mock(RegistrarMensagemTelegramService.class); var ia=mock(RespostaTelegramService.class); var f=mock(FilaEnvioTelegramService.class); var t=mock(TelegramCliente.class);
  var validacao=mock(com.wxn.chatbot.security.ValidacaoClienteService.class);
  var mensagem=new MensagemTelegram(11,20,20,"Ana","/codigo 123456");
  when(i.obterConversa(1L,2L,20,"Ana")).thenReturn(3L);
  when(r.registrar(eq(1L),eq(2L),any(MensagemTelegram.class))).thenReturn(true);
  when(validacao.confirmar(1L,3L,"123456")).thenReturn(true);
  when(f.marcarIncerteza(1,11)).thenReturn(true); when(f.marcarEnviado(1,11)).thenReturn(true);
  assertTrue(new ProcessarMensagemTelegramService(i,r,ia,f,t,mock(TransferenciaTelegramService.class),validacao,mock(CadastroTelegramService.class)).processar(1,2,mensagem));
  var captor=org.mockito.ArgumentCaptor.forClass(MensagemTelegram.class);
  verify(r).registrar(eq(1L),eq(2L),captor.capture());
  assertEquals("[codigo de verificacao omitido]",captor.getValue().texto());
  verifyNoInteractions(ia);
 }
 @Test void etapaDeCadastroRespondeComTecladoSemPassarPelaIa() {
  var i=mock(IdentificacaoTelegramService.class); var r=mock(RegistrarMensagemTelegramService.class); var ia=mock(RespostaTelegramService.class); var f=mock(FilaEnvioTelegramService.class); var t=mock(TelegramCliente.class);
  var cadastro=mock(CadastroTelegramService.class);
  var m=new MensagemTelegram(12,20,20,"Ana","Oi"); when(i.obterConversa(1L,2L,20,"Ana")).thenReturn(3L); when(r.registrar(1L,2L,m)).thenReturn(true);
  when(cadastro.atender(1L,3L,m)).thenReturn(java.util.Optional.of(new CadastroTelegramService.Resposta("Compartilhe", TelegramCliente.Teclado.PEDIR_TELEFONE)));
  when(f.marcarIncerteza(1,12)).thenReturn(true); when(f.marcarEnviado(1,12)).thenReturn(true);
  assertTrue(new ProcessarMensagemTelegramService(i,r,ia,f,t,mock(TransferenciaTelegramService.class),mock(com.wxn.chatbot.security.ValidacaoClienteService.class),cadastro).processar(1,2,m));
  verify(t).enviarMensagem(20,"Compartilhe",TelegramCliente.Teclado.PEDIR_TELEFONE);
  verify(f,never()).preparar(anyLong(),anyLong(),anyLong(),anyString());
  verifyNoInteractions(ia);
 }

 @Test void atualizacaoRepetidaSemResultadoNaoExecutaNegocioNovamente() {
  var i=mock(IdentificacaoTelegramService.class); var r=mock(RegistrarMensagemTelegramService.class); var ia=mock(RespostaTelegramService.class); var f=mock(FilaEnvioTelegramService.class); var t=mock(TelegramCliente.class);
  var transferencia=mock(TransferenciaTelegramService.class); var validacao=mock(com.wxn.chatbot.security.ValidacaoClienteService.class); var cadastro=mock(CadastroTelegramService.class);
  var m=new MensagemTelegram(13,20,20,"Ana","/solicitacoes"); when(i.obterConversa(1L,2L,20,"Ana")).thenReturn(3L); when(r.registrar(1L,2L,m)).thenReturn(false);
  var service=new ProcessarMensagemTelegramService(i,r,ia,f,t,transferencia,validacao,cadastro);
  assertThrows(IllegalStateException.class,()->service.processar(1,2,m));
  verify(f).status(1,13); verifyNoInteractions(ia,t,transferencia,validacao,cadastro);
 }
 @Test void planosRespondeComAConsultaSemPassarPelaIaNemCadastro() {
  var i=mock(IdentificacaoTelegramService.class); var r=mock(RegistrarMensagemTelegramService.class); var ia=mock(RespostaTelegramService.class); var f=mock(FilaEnvioTelegramService.class); var t=mock(TelegramCliente.class);
  var cadastro=mock(CadastroTelegramService.class); var planos=mock(ConsultaServicosTelegramService.class);
  var m=new MensagemTelegram(14,20,20,"Ana","/planos"); when(i.obterConversa(1L,2L,20,"Ana")).thenReturn(3L); when(r.registrar(1L,2L,m)).thenReturn(true);
  when(planos.responder(1L,3L)).thenReturn("Seus planos"); when(f.marcarIncerteza(1,14)).thenReturn(true); when(f.marcarEnviado(1,14)).thenReturn(true);
  var service=new ProcessarMensagemTelegramService(i,r,ia,f,t,mock(TransferenciaTelegramService.class),mock(com.wxn.chatbot.security.ValidacaoClienteService.class),cadastro,null,null,planos);
  assertTrue(service.processar(1,2,m));
  verify(f).preparar(1L,14L,20L,"Seus planos"); verify(t).enviarMensagem(20,"Seus planos"); verifyNoInteractions(ia,cadastro);
 }
}
