# Consulta de solicitações no Telegram

O comando `/solicitacoes` consulta até 20 solicitações persistidas, das mais recentes para as mais antigas. A empresa, a conta e a conversa vêm do canal. O serviço exige cadastro concluído com telefone e verifica o vínculo da conta Telegram com o cliente e a conversa da empresa. Cada resultado apresenta protocolo, tipo e estado.

Sem cadastro concluído, o bot orienta compartilhar o próprio telefone. Se a consulta falhar, informa que ela está indisponível e oferece `/atendente`. A posse de uma conta Telegram e o compartilhamento do telefone não comprovam, por si só, a identidade civil do usuário, inclusive em caso de número reciclado ou conta comprometida.

O comando `/planos` usa o mesmo vínculo com o cadastro do Telegram. A consulta usa dados de demonstração, filtrados pela empresa e pelo cliente. [Fluxo de planos e serviços](planos-servicos.md)

## Testes

No diretório `chatbot`, com Java e Maven disponíveis, execute com banco H2 isolado e integrações desativadas:

```powershell
$env:TELEGRAM_POLLING_ENABLED = 'false'
$env:TESTAR_GROQ_REAL = 'false'
.\mvnw.cmd '-Dspring.profiles.active=test' '-Dtest=ConsultaSolicitacoesTelegramTests,ValidacaoClienteTests' test
```

O teste ponta a ponta usa o bot do ambiente e uma conta do Telegram vinculada a um cadastro de teste com solicitações e planos de demonstração.
