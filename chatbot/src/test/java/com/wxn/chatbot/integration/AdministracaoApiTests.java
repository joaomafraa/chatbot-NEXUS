package com.wxn.chatbot.integration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.wxn.chatbot.model.Atendente;
import com.wxn.chatbot.model.Atendente.PerfilAcesso;
import com.wxn.chatbot.model.Empresa;
import com.wxn.chatbot.security.CredencialAtendente;
import com.wxn.chatbot.telegram.ConsultaServicosTelegramService;

import jakarta.persistence.EntityManager;

// Testes das rotas da HU08.3 com seguranca e banco H2 de verdade.
// Empresa A: admin Ana, atendente Bruno e atendente inativa Carla.
// Empresa B: admin Davi e atendente Elisa (servem para testar acesso entre empresas).
@SpringBootTest(properties =
        "spring.datasource.url=jdbc:h2:mem:administracao-api;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@Transactional
class AdministracaoApiTests {

    private static final String ADMIN_A = "ana.admin@empresa-a.example";
    private static final String ATENDENTE_A = "bruno@empresa-a.example";

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate banco;
    @Autowired private ConsultaServicosTelegramService planosTelegram;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        Empresa empresaA = new Empresa(31L, "Empresa A");
        Empresa empresaB = new Empresa(32L, "Empresa B");
        entityManager.persist(empresaA);
        entityManager.persist(empresaB);

        entityManager.persist(new Atendente(301L, "Ana", ADMIN_A, empresaA, PerfilAcesso.ADMINISTRADOR));
        entityManager.persist(new Atendente(302L, "Bruno", ATENDENTE_A, empresaA, PerfilAcesso.ATENDENTE));
        Atendente carla = new Atendente(303L, "Carla", "carla@empresa-a.example", empresaA, PerfilAcesso.ATENDENTE);
        entityManager.persist(carla);
        entityManager.persist(new Atendente(311L, "Davi", "davi.admin@empresa-b.example", empresaB,
                PerfilAcesso.ADMINISTRADOR));
        entityManager.persist(new Atendente(312L, "Elisa", "elisa@empresa-b.example", empresaB,
                PerfilAcesso.ATENDENTE));
        entityManager.flush();

        // Carla fica inativa para os testes de responsavel e de reativacao.
        Atendente ana = entityManager.find(Atendente.class, 301L);
        carla.desativar(ana);
        entityManager.flush();
    }

    // ---------- Acesso ----------

    @Test
    void semLoginRecebe401() throws Exception {
        mvc.perform(get("/api/admin/atendentes")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = ATENDENTE_A, roles = "ATENDENTE")
    void atendenteComumNaoEntraNaAdministracao() throws Exception {
        mvc.perform(get("/api/admin/atendentes")).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/responsaveis-notificacao")).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/clientes/701/planos")).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/clientes/701/planos").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/clientes/701/planos/1/encerrar").with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/atendentes").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Novo\",\"email\":\"novo@empresa-a.example\",\"perfil\":\"ATENDENTE\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = ATENDENTE_A, roles = "COORDENADOR")
    void coordenadorTambemNaoEntra() throws Exception {
        mvc.perform(get("/api/admin/atendentes")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = ATENDENTE_A, roles = "ADMINISTRADOR")
    void permissaoAntigaDeAdministradorNaoConcedeAcesso() throws Exception {
        mvc.perform(get("/api/admin/atendentes")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "carla@empresa-a.example", roles = "ADMINISTRADOR")
    void sessaoDeAtendenteInativoNaoConcedeAcesso() throws Exception {
        mvc.perform(get("/api/admin/atendentes")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void alteracaoSemCsrfEhRecusada() throws Exception {
        mvc.perform(post("/api/admin/atendentes/302/desativar")).andExpect(status().isForbidden());
        assertTrue(entityManager.find(Atendente.class, 302L).isAtivo());
    }

    @Test
    void scriptDaTelaExigeLogin() throws Exception {
        mvc.perform(get("/administracao.js"))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/entrar"));
    }

    @Test
    @WithMockUser(username = ATENDENTE_A, roles = "ATENDENTE")
    void scriptDaTelaCarregaParaQuemEstaLogado() throws Exception {
        mvc.perform(get("/administracao.js")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void removerDesativaEOcultaSemApagar() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/admin/atendentes/302").with(csrf()))
            .andExpect(status().isNoContent());
        entityManager.flush(); entityManager.clear();
        Atendente removido = entityManager.find(Atendente.class, 302L);
        org.junit.jupiter.api.Assertions.assertFalse(removido.isAtivo());
        assertTrue(removido.isRemovido());
        mvc.perform(get("/api/admin/atendentes")).andExpect(status().isOk())
            .andExpect(content().string(not(containsString(ATENDENTE_A))));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/admin/atendentes/301").with(csrf()))
            .andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/admin/atendentes/304").with(csrf()))
            .andExpect(status().isNotFound());
    }

    // ---------- Atendentes ----------

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void cadastraPlanoDoClienteDaEmpresaEExibeNoTelegram() throws Exception {
        banco.update("""
                insert into clientes (id, nome, empresa_id, numero_telefone, identidade_confirmada)
                values (701, 'Cliente A', 31, '+5581999991111', false),
                       (702, 'Cliente B', 32, '+5581999992222', false),
                       (703, 'Cliente provisório', 31, null, false)
                """);
        banco.update("""
                insert into chatbots (id, nome, empresa_id, mensagem_boas_vindas, ativo)
                values (704, 'Assistente', 31, 'Olá', true)
                """);
        banco.update("""
                insert into conversas (id, cliente_id, empresa_id, chatbot_id, status, data_inicio)
                values (705, 701, 31, 704, 'EM_ATENDIMENTO_AUTOMATICO', current_timestamp)
                """);
        banco.update("""
                insert into telegram_contatos (empresa_id, usuario_id, cliente_id, conversa_id, etapa_cadastro)
                values (31, 123, 701, 705, 'CONCLUIDO')
                """);
        String corpo = """
                {"tipo":"PLANO","nome":"Plano Empresarial","situacao":"ATIVO","inicio":"2025-01-01"}
                """;
        mvc.perform(post("/api/admin/clientes/702/planos").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/admin/clientes/703/planos").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/clientes/701/planos").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"tipo":"PLANO","nome":"Plano Empresarial","situacao":"ATIVO",
                                 "inicio":"2026-12-06","fim":"2026-12-05"}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/clientes/701/planos").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Plano Empresarial"));
        mvc.perform(get("/api/admin/clientes/701/planos"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").isNumber());
        assertTrue(planosTelegram.responder(31, 705, 123).contains("Plano Empresarial"));
        assertTrue(planosTelegram.responder(31, 705, 124).contains("Compartilhar meu telefone"));

        Long planoId = banco.queryForObject(
                "select id from servicos_contratados where cliente_id = 701", Long.class);
        mvc.perform(patch("/api/admin/clientes/702/planos/{planoId}/encerrar", planoId).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/admin/clientes/703/planos/{planoId}/encerrar", planoId).with(csrf()))
                .andExpect(status().isNotFound());

        String rota = "/api/admin/clientes/701/planos/{planoId}/encerrar";
        mvc.perform(patch(rota, planoId)).andExpect(status().isForbidden());
        String hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo")).toString();
        mvc.perform(patch(rota, planoId).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("ENCERRADO"))
                .andExpect(jsonPath("$.fim").value(hoje));
        mvc.perform(patch(rota, planoId).with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.fim").value(hoje));
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get("/api/admin/clientes/701/planos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].situacao").value("ENCERRADO"));
        assertTrue(planosTelegram.responder(31, 705, 123).contains("Plano Empresarial (plano) — encerrado"));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void excluiClienteApenasQuandoTodosOsPlanosEServicosEstaoEncerrados() throws Exception {
        banco.update("""
                insert into clientes (id, nome, empresa_id, identidade_confirmada)
                values (701, 'Cliente A', 31, false), (702, 'Cliente B', 32, false)
                """);
        banco.update("""
                insert into servicos_contratados (empresa_id, cliente_id, tipo, nome, situacao, inicio)
                values (31, 701, 'PLANO', 'Plano A', 'ATIVO', DATE '2025-01-01'),
                       (31, 701, 'SERVICO', 'Serviço A', 'ENCERRADO', DATE '2025-01-01'),
                       (32, 702, 'PLANO', 'Plano B', 'ENCERRADO', DATE '2025-01-01')
                """);
        String rota = "/api/admin/exclusoes/clientes/{id}";
        mvc.perform(delete(rota, 701).with(csrf())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Este cliente ainda tem planos ou serviços ativos ou suspensos."));
        banco.update("update servicos_contratados set situacao = 'SUSPENSO' where cliente_id = 701 and tipo = 'PLANO'");
        mvc.perform(delete(rota, 701).with(csrf())).andExpect(status().isConflict());
        assertEquals(2, banco.queryForObject(
                "select count(*) from servicos_contratados where cliente_id = 701", Integer.class));

        banco.update("update servicos_contratados set situacao = 'ENCERRADO' where cliente_id = 701 and tipo = 'PLANO'");
        mvc.perform(delete(rota, 702).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(delete(rota, 701).with(csrf())).andExpect(status().isNoContent());
        assertEquals(0, banco.queryForObject("select count(*) from clientes where id = 701", Integer.class));
        assertEquals(0, banco.queryForObject(
                "select count(*) from servicos_contratados where cliente_id = 701", Integer.class));
        assertEquals(1, banco.queryForObject(
                "select count(*) from servicos_contratados where cliente_id = 702", Integer.class));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void exclusaoRespeitaVinculosEEmpresa() throws Exception {
        banco.update("""
                insert into clientes (id, nome, empresa_id, identidade_confirmada)
                values (701, 'Cliente A', 31, false), (702, 'Cliente B', 32, false)
                """);
        banco.update("""
                insert into chatbots (id, nome, empresa_id, mensagem_boas_vindas, ativo)
                values (703, 'Assistente', 31, 'Olá', true)
                """);
        banco.update("""
                insert into conversas (id, cliente_id, empresa_id, chatbot_id, status, data_inicio, data_encerramento)
                values (704, 701, 31, 703, 'ENCERRADA', current_timestamp, current_timestamp)
                """);
        banco.update("insert into telegram_atualizacoes (empresa_id, atualizacao_id, conversa_id) values (31, 123, 704)");
        banco.update("insert into conversas_arquivadas (atendente_id, conversa_id) values (301, 704)");
        banco.update("""
                insert into tickets (id, protocolo, descricao, tipo, data_abertura, empresa_id, cliente_id, conversa_origem_id, status)
                values (705, 'TESTE-705', 'Solicitação', 'SUPORTE', current_timestamp, 31, 701, 704, 'PENDENTE')
                """);
        banco.update("""
                insert into leads (id, empresa_id, tipo_contato, contato, origem, necessidade, necessidade_chave, data_criacao)
                values (706, 31, 'EMAIL', 'lead@example.com', 'SITE', 'Orçamento', 'orcamento', current_timestamp)
                """);
        banco.update("insert into lead_conversas (lead_id, conversa_id, empresa_id) values (706, 704, 31)");

        mvc.perform(delete("/api/admin/exclusoes/clientes/702").with(csrf())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/admin/exclusoes/clientes/701").with(csrf())).andExpect(status().isConflict());
        mvc.perform(delete("/api/admin/exclusoes/conversas/704").with(csrf())).andExpect(status().isConflict());
        mvc.perform(delete("/api/admin/exclusoes/leads/706").with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/exclusoes/solicitacoes/705").with(csrf())).andExpect(status().isNoContent());
        banco.update("update conversas set status = 'AGUARDANDO_ATENDENTE', data_encerramento = null where id = 704");
        mvc.perform(delete("/api/admin/exclusoes/conversas/704").with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.mensagem").value("Encerre o atendimento antes de excluir a conversa."));
        banco.update("update conversas set status = 'ENCERRADA', data_encerramento = current_timestamp where id = 704");
        mvc.perform(delete("/api/admin/exclusoes/conversas/704").with(csrf())).andExpect(status().isNoContent());
        assertEquals(1, banco.queryForObject("""
                select count(*) from telegram_atualizacoes_excluidas where empresa_id = 31 and atualizacao_id = 123
                """, Integer.class));
        mvc.perform(delete("/api/admin/exclusoes/clientes/701").with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/exclusoes/clientes")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void removeAnaEncerrandoSomenteAConversaDeDemonstracao() throws Exception {
        banco.update("""
                insert into atendentes (id, nome, email, empresa_id, perfil, ativo)
                values (1, 'Ana (exemplo)', 'ana.exemplo@example.com', 31, 'ATENDENTE', true)
                """);
        banco.update("""
                insert into clientes (id, nome, email, empresa_id, identidade_confirmada)
                values (801, 'Marina', 'marina.exemplo@example.com', 31, false)
                """);
        banco.update("""
                insert into chatbots (id, nome, empresa_id, mensagem_boas_vindas, ativo)
                values (802, 'Assistente de exemplo', 31, 'Olá', true)
                """);
        banco.update("""
                insert into conversas (id, cliente_id, empresa_id, chatbot_id, responsavel_id, status, data_inicio)
                values (900000001, 801, 31, 802, 1, 'EM_ATENDIMENTO_HUMANO', current_timestamp)
                """);

        mvc.perform(delete("/api/admin/atendentes/1").with(csrf())).andExpect(status().isNoContent());
        entityManager.flush();
        assertEquals(true, banco.queryForObject("select removido from atendentes where id = 1", Boolean.class));
        assertEquals("ENCERRADA", banco.queryForObject("select status from conversas where id = 900000001", String.class));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void conversaDeDemonstracaoArquivadaPodeSerExcluidaMesmoAberta() throws Exception {
        banco.update("""
                insert into clientes (id, nome, email, empresa_id, identidade_confirmada)
                values (851, 'Lucas', 'lucas.demo@example.com', 31, false)
                """);
        banco.update("""
                insert into chatbots (id, nome, empresa_id, mensagem_boas_vindas, ativo)
                values (852, 'Assistente de demonstracao 900000011', 31, 'Olá', true)
                """);
        banco.update("""
                insert into conversas (id, cliente_id, empresa_id, chatbot_id, status, data_inicio)
                values (900000011, 851, 31, 852, 'EM_ATENDIMENTO_AUTOMATICO', current_timestamp)
                """);
        mvc.perform(delete("/api/admin/exclusoes/conversas/900000011").with(csrf())).andExpect(status().isConflict());
        mvc.perform(post("/api/arquivo-conversas/900000011").with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/exclusoes/conversas/900000011").with(csrf())).andExpect(status().isNoContent());
        assertEquals(0, banco.queryForObject("select count(*) from conversas where id = 900000011", Integer.class));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void listaSomenteAEquipeDaPropriaEmpresa() throws Exception {
        mvc.perform(get("/api/admin/atendentes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(content().string(not(containsString("Davi"))))
                .andExpect(content().string(not(containsString("Elisa"))));

        mvc.perform(get("/api/admin/atendentes").param("ativo", "false"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Carla"));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void cadastraAtendenteNaEmpresaDoAdmin() throws Exception {
        mvc.perform(post("/api/admin/atendentes").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fernanda\",\"email\":\"Fernanda@Empresa-A.example\",\"perfil\":\"COORDENADOR\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Fernanda"))
                .andExpect(jsonPath("$.email").value("fernanda@empresa-a.example"))
                .andExpect(jsonPath("$.perfil").value("COORDENADOR"))
                .andExpect(jsonPath("$.empresaId").value(31))
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    void recadastraEmailRemovidoComMesmoIdESenhaNova() throws Exception {
        var admin = user(ADMIN_A).roles("ADMINISTRADOR");
        String senhaUrl = "/api/admin/atendentes/302/senha";
        mvc.perform(put(senhaUrl).with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"senha\":\"SenhaAntiga123\"}")).andExpect(status().isNoContent());
        var login = mvc.perform(post("/login").with(csrf()).param("username", ATENDENTE_A)
                .param("password", "SenhaAntiga123")).andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/painel"))
                .andReturn();
        var sessaoAntiga = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(sessaoAntiga);
        mvc.perform(get("/api/historico/fila").session(sessaoAntiga)).andExpect(status().isOk());

        mvc.perform(delete("/api/admin/atendentes/302").with(admin).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/admin/atendentes").with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Bruno de volta\",\"email\":\" " + ATENDENTE_A.toUpperCase(java.util.Locale.ROOT)
                        + " \",\"perfil\":\"COORDENADOR\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(302))
                .andExpect(jsonPath("$.nome").value("Bruno de volta"))
                .andExpect(jsonPath("$.perfil").value("COORDENADOR"))
                .andExpect(jsonPath("$.ativo").value(true));
        entityManager.flush();
        entityManager.clear();
        assertNull(entityManager.find(CredencialAtendente.class, 302L));
        mvc.perform(put(senhaUrl).with(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"senha\":\"SenhaNova456\"}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/historico/fila").session(sessaoAntiga)).andExpect(status().isForbidden());
        mvc.perform(post("/login").with(csrf()).param("username", ATENDENTE_A)
                .param("password", "SenhaNova456"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/painel"));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void emailRepetidoNaMesmaEmpresaDevolve409() throws Exception {
        mvc.perform(post("/api/admin/atendentes").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outro Bruno\",\"email\":\"" + ATENDENTE_A + "\",\"perfil\":\"ATENDENTE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Já existe um atendente com este e-mail na empresa."));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void dadosInvalidosNoCadastroDevolvem400() throws Exception {
        // e-mail sem formato
        mvc.perform(post("/api/admin/atendentes").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Gil\",\"email\":\"gil-sem-arroba\",\"perfil\":\"ATENDENTE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").isString());
        // nome em branco
        mvc.perform(post("/api/admin/atendentes").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"  \",\"email\":\"gil@empresa-a.example\",\"perfil\":\"ATENDENTE\"}"))
                .andExpect(status().isBadRequest());
        // sem perfil
        mvc.perform(post("/api/admin/atendentes").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Gil\",\"email\":\"gil@empresa-a.example\"}"))
                .andExpect(status().isBadRequest());
        // perfil que nao existe
        mvc.perform(post("/api/admin/atendentes").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Gil\",\"email\":\"gil@empresa-a.example\",\"perfil\":\"CHEFE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Os dados enviados estão em um formato inválido."));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void alteraPerfilDesativaEAtiva() throws Exception {
        mvc.perform(patch("/api/admin/atendentes/302/perfil").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"perfil\":\"COORDENADOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("COORDENADOR"));

        mvc.perform(post("/api/admin/atendentes/302/desativar").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(post("/api/admin/atendentes/302/ativar").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void ativarQuemJaEstaAtivoDevolve409() throws Exception {
        mvc.perform(post("/api/admin/atendentes/302/ativar").with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("O atendente já está ativo."));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void adminNaoMexeNoProprioPerfilNemSeDesativa() throws Exception {
        mvc.perform(patch("/api/admin/atendentes/301/perfil").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"perfil\":\"ATENDENTE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Um administrador não pode alterar o próprio perfil."));

        mvc.perform(post("/api/admin/atendentes/301/desativar").with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Um administrador não pode desativar a si mesmo."));

        assertEquals(PerfilAcesso.ADMINISTRADOR, entityManager.find(Atendente.class, 301L).getPerfil());
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void atendenteDeOutraEmpresaPareceQueNaoExiste() throws Exception {
        // 312 = Elisa, da empresa B. A resposta e igual a de um id inexistente (999).
        mvc.perform(get("/api/admin/atendentes/312")).andExpect(status().isNotFound());
        mvc.perform(get("/api/admin/atendentes/999")).andExpect(status().isNotFound());

        mvc.perform(post("/api/admin/atendentes/312/desativar").with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/admin/atendentes/312/perfil").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"perfil\":\"ADMINISTRADOR\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/atendentes/312/senha").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"SenhaNova123\"}"))
                .andExpect(status().isNotFound());

        entityManager.clear();
        Atendente elisa = entityManager.find(Atendente.class, 312L);
        assertTrue(elisa.isAtivo());
        assertEquals(PerfilAcesso.ATENDENTE, elisa.getPerfil());
        assertNull(entityManager.find(CredencialAtendente.class, 312L));
    }

    // ---------- Senha ----------

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void defineSenhaSemDevolverASenha() throws Exception {
        mvc.perform(put("/api/admin/atendentes/302/senha").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"SenhaNova123\"}"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        CredencialAtendente credencial = entityManager.find(CredencialAtendente.class, 302L);
        assertNotNull(credencial);
        // O banco guarda o hash, nunca o texto digitado.
        assertTrue(!credencial.getSenhaHash().equals("SenhaNova123"));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void senhaCurtaDevolve400() throws Exception {
        mvc.perform(put("/api/admin/atendentes/302/senha").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A senha deve ter pelo menos 8 caracteres."));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void respostasNaoTrazemSenhaNemHash() throws Exception {
        mvc.perform(get("/api/admin/atendentes"))
                .andExpect(content().string(not(containsString("senha"))))
                .andExpect(content().string(not(containsString("hash"))));
    }

    // ---------- Responsaveis por notificacao ----------

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void defineEListaResponsaveis() throws Exception {
        mvc.perform(put("/api/admin/responsaveis-notificacao/NOVO_LEAD").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"atendenteIds\":[301,302]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mvc.perform(get("/api/admin/responsaveis-notificacao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].tipo").value("NOVO_LEAD"));

        // Lista vazia tira todo mundo daquele tipo.
        mvc.perform(put("/api/admin/responsaveis-notificacao/NOVO_LEAD").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"atendenteIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void responsavelInativoEhRecusado() throws Exception {
        mvc.perform(put("/api/admin/responsaveis-notificacao/NOVO_TICKET").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"atendenteIds\":[303]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem")
                        .value("Um atendente inativo não pode ser responsável por notificações."));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void responsavelDeOutraEmpresaEhRecusado() throws Exception {
        mvc.perform(put("/api/admin/responsaveis-notificacao/NOVO_TICKET").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"atendenteIds\":[302,312]}"))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/admin/responsaveis-notificacao"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @WithMockUser(username = ADMIN_A, roles = "ADMINISTRADOR")
    void tipoDeNotificacaoInexistenteDevolve400() throws Exception {
        mvc.perform(put("/api/admin/responsaveis-notificacao/QUALQUER_COISA").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"atendenteIds\":[]}"))
                .andExpect(status().isBadRequest());
    }
}
