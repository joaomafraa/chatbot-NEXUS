# Como contribuir com o NEXUS

O NEXUS conecta o atendimento pelo Telegram a um painel web. Este guia explica como preparar o projeto, validar uma mudança e enviá-la para revisão.

## Ambiente local

Use Java 21 e PostgreSQL. Para alterar a home ou o fundo animado do login, use também Node.js 22.12 ou superior e npm. O Maven Wrapper já está no repositório.

Na pasta `chatbot`, copie `.env.example` para `.env` se ainda precisar criá-lo. Preencha `DB_URL`, `DB_USER` e `DB_PASSWORD` com os dados de um banco de desenvolvimento. Para Neon, use uma URL JDBC com `sslmode=require`.

Na raiz do projeto, inicie a aplicação. No Windows, execute no PowerShell:

```powershell
cd chatbot
$env:SPRING_CONFIG_IMPORT = 'file:.env[.properties]'
.\mvnw.cmd spring-boot:run
```

No macOS ou Linux:

```bash
cd chatbot
SPRING_CONFIG_IMPORT='file:.env[.properties]' ./mvnw spring-boot:run
```

A home fica em `http://localhost:8080/` e o painel em `/painel`, com acesso por `/entrar`. Se precisar preparar a primeira credencial do ambiente, consulte o [bootstrap do administrador](docs/administracao-atendentes.md#primeira-credencial-administrativa).

Para testar o Telegram ou a IA, consulte o [README](README.md#configurar-as-integrações). Mantenha o polling desativado no ambiente local quando outra instância já estiver recebendo mensagens com o mesmo token. Guarde senhas, tokens e chaves no ambiente local ou no gerenciador de variáveis do deploy.

## Onde trabalhar

| Área | Pasta |
| --- | --- |
| Domínio, serviços, repositórios, APIs e integrações | `chatbot/src/main/java/com/wxn/chatbot/` |
| Testes do backend | `chatbot/src/test/` |
| Migrações Flyway | `chatbot/src/main/resources/db/migration/` |
| Home em React e animação do login | `chatbot/abertura/` |
| Painel e arquivos estáticos do Spring | `chatbot/src/main/resources/static/` |
| Documentação técnica | `docs/` |

Antes de alterar uma migração ou um repositório de dados compartilhado, combine a mudança com a equipe. Para evoluir um esquema já aplicado, crie uma nova migração Flyway com numeração livre. Em funções que lidam com clientes, conversas, documentos ou tickets, preserve o isolamento por empresa e derive as permissões da sessão ou do canal autenticado.

## Validar uma mudança

- **Backend.** Na pasta `chatbot`, rode `.\mvnw.cmd clean verify` no Windows ou `./mvnw clean verify` no macOS ou Linux. A suíte padrão usa H2 e integrações simuladas. Cubra regras novas e regressões com um teste adequado ao fluxo.
- **Home.** Na pasta `chatbot/abertura`, rode `npm ci` e `npm run build`. Versione a saída correspondente em `chatbot/src/main/resources/static/abertura/`, pois ela é servida pelo Spring e usada no deploy. Confira a home no desktop e no celular.
- **Painel e integrações.** Teste o caminho alterado com uma conta do perfil correto. Use dados fictícios em exemplos, capturas de tela e gravações.

## Enviar para revisão

Atualize a `main` e abra uma branch para a mudança:

```bash
git switch main
git pull --ff-only origin main
git switch -c feat/nome-da-mudanca
```

Faça commits pequenos com mensagens em português, no padrão do projeto. Exemplos:

- `feat: mostrar notificações de novos chamados`
- `fix: preservar histórico ao arquivar uma conversa`
- `docs: explicar como executar a home localmente`

Envie a branch ao GitHub e abra um pull request para a `main`. Inclua o problema resolvido, o que mudou, como você testou e, se houver alteração visual, uma captura. Destaque migrações e novas variáveis de ambiente, com os nomes e exemplos em `.env.example`.
