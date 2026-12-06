package com.wxn.chatbot.telegram;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Organiza os botões e traduz pedidos explícitos para os comandos já existentes. */
final class NavegacaoTelegram {
    static final String ENCERRAR_SIM = "Sim, encerrar";
    static final String ENCERRAR_NAO = "Continuar atendimento";

    static final List<List<Opcao>> MENU = List.of(
            List.of(new Opcao("Abrir chamado", "/chamado"), new Opcao("Pedir orçamento", "/orcamento")),
            List.of(new Opcao("Minhas solicitações", "/solicitacoes"), new Opcao("Meus planos", "/planos")),
            List.of(new Opcao("Demonstração", "/demonstracao"), new Opcao("Reunião", "/reuniao")),
            List.of(new Opcao("Visita técnica", "/visita"), new Opcao("Falar com atendente", "/atendente")));

    static final String APRESENTACAO = """
            Como posso ajudar? Escolha um botão ou escreva o que precisa.
            """.strip();

    private static final Map<String, String> PEDIDOS = Map.ofEntries(
            Map.entry("suporte", "/suporte"), Map.entry("comercial", "/comercial"),
            Map.entry("pedir demonstracao", "/demonstracao"), Map.entry("pedir reuniao", "/reuniao"),
            Map.entry("pedir visita tecnica", "/visita"), Map.entry("encerrar conversa", "/encerrar"),
            Map.entry("cancelar pedido", "/cancelar"),
            Map.entry("abrir um chamado", "/chamado"), Map.entry("abrir chamado de suporte", "/chamado"),
            Map.entry("pedir um orcamento", "/orcamento"), Map.entry("solicitar orcamento", "/orcamento"),
            Map.entry("falar com um atendente", "/atendente"), Map.entry("falar com uma pessoa", "/atendente"),
            Map.entry("ver minhas solicitacoes", "/solicitacoes"), Map.entry("consultar minhas solicitacoes", "/solicitacoes"),
            Map.entry("planos", "/planos"), Map.entry("ver meus planos", "/planos"), Map.entry("consultar meu plano", "/planos"),
            Map.entry("solicitar uma demonstracao", "/demonstracao"), Map.entry("agendar uma reuniao", "/reuniao"),
            Map.entry("solicitar uma visita tecnica", "/visita"), Map.entry("cancelar", "/cancelar"),
            Map.entry("menu", "/menu"), Map.entry("ajuda", "/menu"), Map.entry("/ajuda", "/menu"));

    private static final Pattern CAPACIDADES = Pattern.compile(
            "(?:o ?q(?:ue)?|que) (?:(?:voce|vc|vce) )?pode+ fazer(?: por mim)?|como (?:voce |vc )?pode me ajudar");

    private NavegacaoTelegram() { }

    record Opcao(String rotulo, String comando) { }

    static String comando(String entrada) {
        String frase = normalizar(entrada);
        if (CAPACIDADES.matcher(frase).matches()) return "/menu";
        for (var linha : MENU) {
            for (var opcao : linha) {
                if (normalizar(opcao.rotulo()).equals(frase)) return opcao.comando();
            }
        }
        String pedido = frase.replaceFirst("^(?:eu )?(?:quero|gostaria de|preciso) ", "");
        return PEDIDOS.getOrDefault(pedido, entrada);
    }

    static String normalizar(String texto) {
        return Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[?!.,]+$", "").replaceAll("\\s+", " ").strip();
    }
}
