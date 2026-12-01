# Nexus Play — API e painel administrativo (versão inicial)

Este diretório contém a primeira implementação do backend do Nexus Play.
É **código-fonte**, não um servidor publicado. A TV Box só conseguirá entrar com usuário real
depois que esta API e um banco PostgreSQL estiverem hospedados e configurados.

## Requisitos
- Node.js 20 ou superior
- PostgreSQL 14+
- Domínio HTTPS com certificado válido para produção
- URLs de transmissões que você possui ou tem autorização de distribuir

## Instalação local

1. Crie um banco PostgreSQL dedicado e execute o arquivo `schema.sql`.
2. No diretório `backend`, execute `npm install`.
3. Configure as variáveis de ambiente (por exemplo, em seu gerenciador de segredos):
   - `DATABASE_URL`: string de conexão PostgreSQL, incluindo usuário e senha
   - `DATABASE_SSL=true`: habilite quando seu provedor exigir SSL
   - `NEXUS_JWT_SECRET`: string aleatória com pelo menos 32 bytes; **nunca envie ao Git**
   - `PORT`: opcional, padrão 4000
4. Para configurar a primeira conta admin, configure `NEXUS_ADMIN_USERNAME` e
   `NEXUS_ADMIN_PASSWORD` (mínimo de 12 caracteres) e execute `node bootstrap-admin.mjs`.
   **Reexecutar sem autorização não muda contas existentes.** Para redefinir a
   senha de um administrador já criado, confirme explicitamente
   `CONFIRM_ADMIN_PASSWORD_RESET=SIM node bootstrap-admin.mjs`; essa ação
   revoga sessões anteriores. O comando nunca promove uma conta viewer.
5. Inicie com `npm start` e acesse `http://localhost:4000/admin`.
6. Acesse `/health` para verificar que o processo HTTP está ativo (não testa o banco).

## Painel web
- Autenticação de administrador (sem registro público)
- Criação/listagem de usuários e ativação/desativação de contas
- Criação, listagem e exclusão de conteúdos, com tipo, sinopse e URL
- Resumo de usuários, conteúdos e reproduções ativas
- Tokens guardados apenas na memória do navegador; recarregar a página encerra sessão

## Compatibilidade com o aplicativo Android
- `POST /auth/login` → `{token,role,username}`
- `GET /catalog` → lista com `id,title,kind,synopsis,has_stream`
- `GET /favorites`, `POST /favorites/:id`, `DELETE /favorites/:id`
- `POST /playback/start` → `{session_id,stream_url}`
- `POST /playback/:id/heartbeat` e `POST /playback/:id/stop`

Todas as rotas privadas verificam usuários ativos e validade de conta.
Sessões de reprodução têm 90 segundos de validade renováveis e limite básico de 2 sessões
simultâneas por usuário. **Este limite é apenas do backend**: a URL de transmissão é
retornada ao aparelho e não é protegida contra compartilhamento fora do serviço.
Produção comercial exige proteção na origem, URLs assinadas com curta duração,
rate limiting, monitoramento, backups, logging e revisão de segurança.

## Cuidados
- Não publicar credenciais, `DATABASE_URL`, senha ou chave JWT no GitHub.
- Não usar URLs de transmissões de terceiros sem direitos e permissões de distribuição.
- Proteger a aplicação com HTTPS e rede/conta administrativa controlada.
- Use banco separado do banco de outros sistemas.
- Sem implantação ou configuração de PostgreSQL, este backend **não estará acessível online**.

## Execução local com Docker Compose (nova opção)

1. Instale Docker com o plugin Compose.
2. No diretório `backend`, copie `.env.example` para `.env` e substitua todos os valores de exemplo.
   Mantenha `POSTGRES_PASSWORD` e a senha embutida em `DATABASE_URL` idênticas.
   Se houver caracteres especiais na senha, aplique codificação URL na string de conexão.
3. Execute `docker compose up -d --build`.
4. Crie ou atualize o administrador:
   `docker compose run --rm -e NEXUS_ADMIN_USERNAME -e NEXUS_ADMIN_PASSWORD api node bootstrap-admin.mjs`.
   Antes desse comando, exporte as duas variáveis em seu terminal. O arquivo `.env`
   é utilizado pelo Compose para interpolação, mas não injeta automaticamente as
   variáveis de administrador no contêiner.
5. Acesse `http://127.0.0.1:4000/admin` para abrir o painel local.
6. `docker compose logs -f api` mostra os logs do servidor; `docker compose down` encerra os serviços
   sem excluir o volume de dados.

O script `schema.sql` é executado somente na inicialização de um volume PostgreSQL vazio.
Mudanças futuras na estrutura do banco devem usar migrações versionadas e backups.
**Não execute `docker compose down -v` em um ambiente com dados importantes**:
isso apaga o volume do PostgreSQL.

A porta 4000 fica vinculada apenas a `127.0.0.1`, portanto não é acessível
diretamente de uma TV Box na rede. Para conectar um aparelho de verdade,
hospede a API atrás de proxy HTTPS e configure sua URL pública no APK.
O Docker Compose fornecido é uma referência de desenvolvimento, **não uma
configuração pronta para operar em produção**.

A validação automática do backend agora inclui a construção da imagem Docker
e testes de integração com PostgreSQL temporário; não utiliza credenciais reais.

## Edição do catálogo (painel administrativo)

A tabela de conteúdos agora permite **editar título e sinopse**, **publicar/despublicar**
e **alterar o link HTTPS**. Essas operações usam a rota autenticada
`PATCH /admin/content/:id` e exigem perfil administrador.
Ao despublicar um conteúdo, novas reproduções são bloqueadas e as sessões
ativas desse conteúdo são removidas do banco. Um player que já recebeu a URL
ainda poderá continuar a transmitir se a origem não tiver proteção própria.
URLs inseridas pelo painel de edição devem usar HTTPS; usar apenas fontes autorizadas.

## Monitoramento de saúde da API

- `GET /health`: confirma que o processo HTTP está ativo, sem consultar o banco.
- `GET /ready`: consulta PostgreSQL e retorna `200 {"ready":true}` se o serviço estiver pronto ou `503 {"ready":false}` se não conseguir acessar o banco.

O Docker Compose utiliza `/ready` no healthcheck do contêiner da API, para indicar falhas de conexão com o banco. Não são expostos detalhes nem credenciais da conexão nas respostas.

## Encerramento seguro

Ao receber `SIGTERM` ou `SIGINT`, a API interrompe novos atendimentos,
aguarda o encerramento do servidor HTTP e fecha o pool de conexões PostgreSQL.
Existe um limite de dez segundos para evitar encerramentos presos indefinidamente.
O pipeline testa o envio de `SIGTERM` depois dos testes de integração.

Isto prepara o serviço para reinícios de contêineres; a estratégia de atualização
sem indisponibilidade e a configuração de um proxy HTTPS ainda precisam ser definidas.

## Implantação de referência com HTTPS (não executada)

Há uma configuração **opcional** para um servidor Linux próprio:
`compose.prod.yaml`, `Caddyfile` e `.env.production.example`.
Ela inclui PostgreSQL em rede interna, API acessível apenas pelo proxy
e Caddy nas portas 80 e 443 com emissão automática de certificado TLS.

1. Registre um domínio ou subdomínio e aponte seu DNS para o servidor.
2. Configure o firewall para permitir **80/TCP, 443/TCP e 443/UDP**.
   Não exponha a porta 5432 do PostgreSQL nem a porta 4000 da API.
3. Copie `.env.production.example` para `.env.production` e substitua TODOS
   os dados ilustrativos por segredos reais e um domínio público próprio.
   A senha de `POSTGRES_PASSWORD` deve coincidir com a embutida em `DATABASE_URL`,
   com codificação URL adequada para caracteres especiais.
4. Execute `docker compose --env-file .env.production -f compose.prod.yaml up -d --build`.
5. Depois de o banco subir, configure a conta administrativa com variáveis
   `NEXUS_ADMIN_USERNAME` e `NEXUS_ADMIN_PASSWORD` exportadas no terminal,
   executando `docker compose --env-file .env.production -f compose.prod.yaml run --rm -e NEXUS_ADMIN_USERNAME -e NEXUS_ADMIN_PASSWORD api node bootstrap-admin.mjs`.
6. Verifique `https://SEU_DOMINIO/ready`, depois abra
   `https://SEU_DOMINIO/admin`. Configure o APK release com
   `-PnexusReleaseApiBaseUrl=https://SEU_DOMINIO` e assine-o com sua chave
   privada de distribuição Android.

O proxy precisa acessar os servidores de certificados para emitir HTTPS.
O Docker Compose é apenas uma **referência de implantação para um único host**;
não inclui backups agendados, backups externos, migrações versionadas, retenção
de logs, distribuição de mídia, proteção na origem dos vídeos, política de privacidade,
monitoramento contínuo, recuperação de desastres ou proteção robusta contra ataques.
Não coloque usuários reais nem venda o serviço antes de completar essas etapas.
O domínio `api.example.com` é apenas ilustrativo e não aponta para esta aplicação.

## Renovação e validade das contas de clientes

O painel permite alterar a data de vencimento dos clientes já cadastrados.
Use **Alterar validade** na tabela de usuários para escolher uma data no
formato AAAA-MM-DD ou deixar o campo vazio para retirar o vencimento.
A data é interpretada no final do dia em UTC; a interface mostra a data
em UTC e sinaliza contas vencidas. Para cobrança real, será necessário definir
formalmente o fuso horário e a regra comercial de vencimento.

A API também fornece `POST /admin/users/:id/expiry` com um corpo
`{"expires_at":"2027-01-31T23:59:59.999Z"}` ou
`{"expires_at":null}` para contas sem vencimento.
Somente administradores podem alterar a validade de usuários do tipo `viewer`.
A API continua verificando data e status de cada conta nas rotas privadas.
Este mecanismo **não processa pagamentos** nem renova assinaturas automaticamente.

## Redefinição de senha e revogação de sessões

O administrador agora pode usar **Redefinir senha** na tabela de clientes.
A API fornece `POST /admin/users/:id/password` (perfil admin obrigatório)
com `{"password":"SENHA_NOVA_DE_12_OU_MAIS_CARACTERES"}`. A senha não é
armazenada em texto simples: o servidor grava um hash com salt `scrypt`.
O comando revoga tokens anteriores por `token_version` e encerra
as sessões de reprodução registradas para a conta. O cliente precisa
fazer login novamente; senhas anteriores deixam de funcionar.

**Banco já existente:** antes de iniciar esta versão da API, execute
`psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f migrations/001_token_version.sql`.
Para o Compose de produção, rode a migração usando um cliente PostgreSQL
com acesso controlado e faça backup antes. O script inicial `schema.sql`
**não** reaplica modificações automaticamente em volumes já criados.

Recomendações para comercialização: o painel usa formulário com campo de
senha oculto e confirmação; implemente
segurança contra ataques de força bruta distribuídos, autenticação
multifator para administradores, auditoria de alterações e proteção
efetiva na origem dos vídeos. O token revogado bloqueia novas chamadas
à API, mas não cancela imediatamente a reprodução de uma URL pública
já entregue ao aparelho.

## Backups e testes de recuperação

O script `backend/backup-db.sh` faz um backup **manual** do PostgreSQL
utilizado por `compose.prod.yaml`, no formato customizado do `pg_dump`.
Execute-o no servidor a partir do diretório do projeto:
`bash backup-db.sh`.

- Por padrão ele lê `.env.production` e grava em `backups/`, que está
  ignorado pelo Git. É possível usar `NEXUS_ENV_FILE` e
  `NEXUS_BACKUP_DIR` para escolher outros caminhos.
- Os arquivos são criados com permissões restritas (somente o proprietário).
  Não os coloque em pastas públicas, GitHub ou serviços sem criptografia.
- O script **não agenda nem apaga backups**. Para produção configure uma
  agenda externa, retenção, cópia criptografada fora do servidor e alertas.
- Antes de cada atualização do banco, crie backup e teste a restauração.

**Teste de restauração sem afetar o banco real:** crie um PostgreSQL
**separado e vazio**, com um banco temporário, e utilize
`pg_restore --no-owner --no-acl --exit-on-error --dbname=SEU_BANCO_TEMPORARIO ARQUIVO.dump`.
Nunca execute `pg_restore` em cima do banco de produção sem procedimento
de recuperação validado. Verifique também os dados e a integridade depois
da restauração.

O CI verifica a sintaxe do script e testa uma operação de `pg_dump` e
`pg_restore` entre dois bancos temporários. Isso não substitui testes
periódicos dos backups reais de produção.

## Planos e vínculo comercial (sem pagamentos)

O painel permite cadastrar planos com nome, preço em **centavos de real**
(`price_cents`), duração em dias (`duration_days`) e status ativo/inativo.
O administrador pode atribuir ou retirar um plano de um cliente pelo botão
**Alterar plano**. Planos inativos não podem ser atribuídos a novos clientes.

Rotas restritas a administradores:
- `GET /admin/plans` lista os planos;
- `POST /admin/plans` recebe `{"name":"Mensal","price_cents":2990,"duration_days":30}`;
- `POST /admin/plans/:id/status` recebe `{"active":false}`;
- `POST /admin/users/:id/plan` recebe `{"plan_id":"UUID"}` ou `{"plan_id":null}`.

**A atribuição de um plano é apenas administrativa:** não cobra, não
altera automaticamente o vencimento e não habilita nem restringe catálogos.
O acesso continua dependendo do status da conta e da data configurada
individualmente. Para comercialização será preciso implementar pagamentos,
regras de renovação, histórico de transações e conciliação de webhooks.

Em banco existente, faça backup e execute **antes** de publicar a API:
`psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f migrations/002_plans.sql`.
O arquivo também é seguro para ser reaplicado.

## Histórico de pagamentos manuais

O painel permite registrar um pagamento para um cliente com valor em reais,
forma de pagamento, status **Pendente/Pago**, referência única e observação.
O registro guarda o administrador que o lançou e uma cópia do plano atribuído
ao cliente naquele momento, quando houver.

- `GET /admin/payments`: últimos 500 lançamentos (admin).
- `POST /admin/payments`: recebe `user_id`, `amount_cents`, `method`
  (`pix`, `cash`, `transfer`, `card` ou `other`), `status`
  (`pending` ou `paid`), `reference` única e `note` opcional.
- `POST /admin/payments/:id/confirm`: muda de pendente para pago apenas uma vez.
- A referência única reduz lançamentos acidentais duplicados; use um
  identificador diferente para pagamentos realmente distintos.
- O sistema **não movimenta dinheiro, não confirma recebimento no banco,
  não envia cobrança, não trata estornos e não renova assinaturas**
  automaticamente. Um pagamento marcado como pago é uma declaração
  manual do administrador, não comprovante de liquidação financeira.
- **Banco já existente:** faça backup e execute
  `psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f migrations/003_manual_payments.sql`
  antes de atualizar a API. A migração é idempotente.

Para integrar um provedor de pagamentos futuramente, será preciso verificar a
autenticidade de webhooks, reconciliar operações pelo identificador do provedor,
registrar reembolsos e aplicar regras de renovação numa transação idempotente.

## Renovação manual de acesso (sem pagamento automático)

No painel, o botão **Renovar manualmente** está disponível na conta do cliente.
Ele exige que o cliente tenha um plano **ativo** e uma data de validade já
definida. O administrador confirma expressamente a extensão antes de aplicá-la.

- `POST /admin/users/:id/renew` recebe
  `{"reference":"REFERENCIA_UNICA_DA_RENOVACAO"}`; a referência deve ter
  entre 8 e 120 caracteres. A operação é restrita a administradores.
- Se a conta ainda não venceu, os dias do plano são somados à validade
  atual. Se venceu, contam da data/hora da renovação.
- A alteração é atômica e registrada em `manual_renewals`, com plano,
  duração, validade anterior e nova, administrador e referência.
- `GET /admin/renewals` lista as últimas 500 renovações para auditoria.
- Reutilizar uma referência não acrescenta dias outra vez (retorna 409).
- **Não cria lançamentos financeiros, não processa cobranças, não confere
  recebimento, não ativa usuários desativados e não funciona automaticamente.**

Para bancos existentes, depois de criar um backup execute
`psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f migrations/004_manual_renewals.sql`
antes de iniciar a nova versão. A migração pode ser reaplicada.

## Abrir o painel verdadeiro no Windows (sem hospedagem pública)

O painel é servido pela API em **http://localhost:4000/admin**.
`localhost` é o próprio computador em que a API está rodando; o link
**não funciona em outros dispositivos nem dentro do GitHub**.

Para abrir rapidamente no Windows:
1. Instale o **Docker Desktop** e deixe-o aberto e iniciado.
2. Baixe ou clone o repositório e entre na pasta `backend` no PowerShell.
3. Execute `powershell -ExecutionPolicy Bypass -File .\\start-local.ps1`.
4. O script gera segredos locais se ainda não existir `.env`, inicia
   PostgreSQL e a API, aplica as migrações de banco e pede que você
   escolha usuário e senha do administrador.
5. Abra **http://localhost:4000/admin** no navegador do **mesmo PC**.
   Entre com o usuário/senha que você acabou de escolher.

A senha administrativa deve ter no mínimo 12 caracteres e não é
publicada no GitHub. Nunca compartilhe suas senhas reais, o arquivo
`.env` ou o banco. Reexecutar o script redefine a senha da conta
administrativa escolhida, revogando tokens antigos dessa conta.
O script não implanta um servidor público, não configura HTTPS local
e não substitui proteção, backups e gestão de produção.

## Melhorias de produtividade do painel

O painel contém navegação por seções, indicadores de clientes, contas
vencidas e com vencimento em sete dias, registros manuais de pagamentos
pendentes e confirmados, filtros de cliente e pagamento e exportações CSV.
**Os totais de pagamentos e suas exportações se referem aos últimos
500 registros recuperados**, não são um balanço financeiro completo.
Os filtros e os CSVs funcionam no navegador do administrador,
sem enviar dados a provedores de analytics ou planilhas externos.
Proteja também os arquivos CSV exportados porque contêm informações
de clientes. Não existe faturamento/renovação automática.

## Novo painel administrativo — Command Center

O painel **real** em `/admin` agora usa a identidade visual aprovada
(Command Center): menu lateral azul-marinho com ícones SVG internos para
Visão geral, Clientes, Planos, Pagamentos manuais, Conteúdos e Renovações;
destaque roxo no painel, tabelas e ações administrativas existentes.

Depois de entrar com uma conta administradora, escolha uma seção no
menu lateral. A visão geral utiliza dados obtidos da API autenticada,
incluindo alertas de clientes vencidos/que vencem nos próximos sete dias
e pagamentos ainda pendentes de confirmação. Não são dados fictícios
nem um gráfico decorativo. Os lançamentos financeiros exibidos são
limitados à última página de 500 registros da API.

A prévia pública do estilo continua **separada**, em
https://nexus-play-command-center.vercel.app/ e contém exclusivamente
dados de demonstração. Não utilize credenciais do painel real nela.
Nenhuma alteração visual acrescenta cobrança ou renovação automática.

## Relatório financeiro manual — totais globais e seis meses

O painel Command Center mostra registros de recebimentos informados
manualmente pelo administrador. **O sistema não cobra, não renova
automaticamente e não faz conciliação bancária.**

- `GET /admin/finance/summary`: autenticado e exclusivo a administradores.
  Traz quantidades e somas em centavos de todos os lançamentos
  `paid` e `pending`; não depende do limite de 500 linhas da tabela.
  Valores monetários são retornados em texto decimal para evitar
  perdas de precisão no JavaScript.
- `GET /admin/finance/monthly`: últimos seis meses (incluindo o atual),
  agregados por `paid_at` e somente status `paid`. Meses sem recebimentos
  aparecem com zero. O gráfico da visão geral usa esses resultados reais
  do banco e não envia informações a serviços externos.

**Importante:** `paid` significa que alguém marcou o registro como
recebido; não é confirmação por PIX/banco. O histórico e os arquivos CSV
de pagamentos continuam exibindo no máximo os 500 registros mais recentes.
Ações e permissões de clientes não mudaram.

## Publicação em servidor Linux — verificação segura (ainda não executada)

A implantação real continua **pendente**. Para o ambiente de produção com
PostgreSQL em Docker Compose, Caddy e HTTPS, são necessários um domínio real,
um servidor Linux controlado, portas 80/443 e um processo de backups externos.

1. Crie `.env.production` localmente com base em
   `.env.production.example`; jamais registre esse arquivo no GitHub.
   Use senha do banco aleatória com pelo menos 20 caracteres e uma chave
   `NEXUS_JWT_SECRET` **diferente**, aleatória, com 48 bytes ou mais.
   Uma senha que tenha `@`, `:`, `/`, `%` ou símbolos reservados deve
   ser corretamente percent-encoded apenas dentro de `DATABASE_URL`.
2. No diretório `backend`, com **Node 22 ou superior**, execute
   `node --env-file=.env.production production-preflight.mjs`.
   A verificação não imprime credenciais e recusa domínios de teste,
   valores de exemplo, senhas inadequadas ou configuração incompatível.
   Essa verificação **não testa** posse de domínio, DNS ou a rede.
3. Antes do primeiro uso com um banco novo, confira
   `docker compose --env-file .env.production -f compose.prod.yaml config`.
   O arquivo `schema.sql` será aplicado **somente ao criar um volume novo**
   do PostgreSQL. Se o banco já existe, a montagem do schema não reaplica
   alterações automaticamente.
4. Depois de iniciar o banco de forma controlada e guardar **backup externo**
   testado, execute `CONFIRM_PRODUCTION_MIGRATION=SIM bash migrate-prod.sh`
   para criar uma cópia local adicional validada e aplicar as migrações
   SQL 001 a 004 idempotentemente. A execução não cria cobranças nem usuários.
   Ela interrompe em qualquer erro e **não equivale a migração transacional
   de toda a sequência**: tenha um plano de restauração.
5. Suba API e Caddy com a configuração revisada, confirme a resposta HTTPS
   de `/ready`, o login administrativo e o funcionamento no aplicativo.
   Não abra PostgreSQL ou a API diretamente para a internet. Use apenas
   o proxy HTTPS. Configure backups criptografados fora do servidor, alertas,
   firewall, atualizações de segurança e teste de restauração.
6. O admin inicial é criado separadamente e com uma senha forte;
   não use senhas fictícias, exemplos deste repositório nem credenciais
   enviadas em conversas. **A publicação comercial não foi realizada.**

O `migrate-prod.sh` exige confirmação explícita, valida configurações e
produz um backup local protegido antes de executar SQL. Esse backup não
substitui um backup externo nem uma política de retenção.

## Auditoria HTTPS após a publicação (somente leitura)

Quando o servidor definitivo estiver **realmente publicado**, execute no
diretório `backend`:

```bash
node verify-production.mjs https://api.seudominio.com.br
```

Substitua o exemplo pelo domínio HTTPS **real**. Não inclua usuário,
senha, token, porta, caminho ou parâmetros. A verificação usa somente
requisições `GET`, não pede credenciais e não altera clientes,
conteúdos nem pagamentos.

Ela confirma:
- `/health` respondendo `200` e `/ready` confirmando PostgreSQL
- `/catalog` e `/admin/summary` respondendo `401` sem autenticação
- `/admin` com CSP, `X-Frame-Options`, `X-Content-Type-Options` e HSTS
- ausência de redirecionamentos inesperados em cada consulta

A verificação falha com código diferente de zero se encontrar um
problema. **Não equivale a auditoria de segurança completa**: ainda
são obrigatórios DNS/HTTPS reais, backup e restauração, firewall,
revisão de permissões, login funcional e teste em TV Box física.
Os testes automatizados locais, sem acessar serviços externos,
ficam em `verify-production.test.mjs`.

Nenhum domínio de produção foi configurado ou testado externamente
nesta etapa do desenvolvimento.

## Proteção adicional dos backups manuais

O comando `bash backup-db.sh` (executado com o ambiente de produção
configurado) agora grava o backup primeiro em um arquivo **temporário
privado** e valida o formato PostgreSQL usando `pg_restore --list`
antes de criar o nome definitivo. Se a exportação ou a leitura falhar,
o arquivo temporário é excluído e nenhum backup é anunciado como concluído.

Essa checagem detecta cabeçalhos/estrutura inválidos, mas **não prova
que todos os dados podem ser restaurados**. Continue realizando testes
de restauração em outro banco isolado e mantendo cópias cifradas fora
do servidor. O script não apaga arquivos antigos e não implementa
retenção automática.

## Testar restauração completa sem tocar no banco verdadeiro

Para validar um backup local do Nexus Play de maneira mais rigorosa, execute
em uma máquina com Docker e espaço/memória disponível:

```bash
bash test-backup-restore.sh /caminho/para/nexus-play-backup.dump
```

Esse script **não usa o banco de produção** nem pede sua senha. Ele
cria um PostgreSQL 16 **descartável**, sem rede e sem portas publicadas,
com dados temporários em memória (`tmpfs`, limite de 1 GiB), monta o
arquivo `.dump` apenas para leitura, cria um banco de teste e executa
`pg_restore --exit-on-error` integralmente. A operação falha se não
conseguir restaurar ou se não houver tabelas de aplicação. O contêiner
e os dados temporários são eliminados ao término, inclusive nos erros.

**Atenção:** para backups grandes, o limite de 1 GiB pode ser insuficiente,
e o script interromperá o teste. Ele não prova a recuperação de arquivos
externos (imagens, certificados, DNS, segredos ou mídia) nem substitui
a política de backups criptografados em local externo. Teste sempre em
máquina controlada, pois o conteúdo restaurado é confidencial.

O GitHub Actions executa esse mesmo teste usando **somente o banco fictício
criado para CI**. Nenhum backup de clientes reais é enviado ao GitHub.

## Implantação controlada com confirmação explícita

O script `deploy-prod.sh` organiza as etapas técnicas da primeira implantação
ou de uma atualização **em servidor Linux já preparado**. Ele não compra
domínio, não configura DNS/firewall, não cria o primeiro administrador e
não publica nada por conta própria.

Primeiro, copie `.env.production.example` para `.env.production` **somente no
servidor privado**, substitua os exemplos por segredos aleatórios
independentes e proteja o arquivo com `chmod 600 .env.production`.
Nunca envie esse arquivo ao GitHub ou ao chat.

No diretório `backend`, execute inicialmente:

```bash
bash deploy-prod.sh
```

Sem a variável `CONFIRM_NEXUS_DEPLOY=SIM`, o script **somente valida** os
segredos, o formato do domínio e a configuração do Docker Compose.
Ele não cria contêineres, não toca no banco e não publica portas.
É possível usar `NEXUS_ENV_FILE=/caminho/privado/.env.production`.

Depois de garantir DNS, portas 80/443, estratégia de backup externo
criptografado e teste de restauração, um operador autorizado poderá
efetuar a implantação com as **duas confirmações explícitas**:

```bash
CONFIRM_EXTERNAL_BACKUP=SIM CONFIRM_NEXUS_DEPLOY=SIM bash deploy-prod.sh
```

O script confirma as configurações, inicia **apenas** o PostgreSQL interno
até ele estar saudável, executa `migrate-prod.sh` (que realiza outro
backup local verificado antes das migrações) e só então constrói/inicia
a API e o proxy Caddy. Se algum comando falhar, a implantação para.
Contêineres já iniciados não são revertidos automaticamente; exige
plano de rollback. O procedimento é **para operador experiente**,
não uma autorização para publicar sem revisão.

Depois de iniciar, será necessário criar o administrador de forma
controlada, validar o HTTPS real com `verify-production.mjs`, conferir
permissões/backup e testar o aplicativo Android TV. O teste automático
de CI utiliza configuração fictícia **somente no modo de validação**:
nenhuma implantação de produção é executada pelo GitHub.

**Status:** o script foi criado, mas nenhum servidor ou domínio real
foi configurado ou publicado nesta conversa.

## Criação e recuperação do administrador

O primeiro administrador é criado separadamente da implantação HTTPS.
**Nunca** coloque `NEXUS_ADMIN_PASSWORD` em um commit, URL, captura de
tela ou mensagem pública. Use um segredo protegido no ambiente privado,
com acesso limitado ao operador do servidor.

O comando `node bootstrap-admin.mjs` funciona somente se o nome de
usuário ainda não existir. Ele rejeita nomes já utilizados por usuários
comuns, impedindo que a configuração inicial converta acidentalmente
um cliente em administrador.

Para atualizar uma senha de administrador existente, após confirmar
sua identidade e os backups do ambiente, defina
`CONFIRM_ADMIN_PASSWORD_RESET=SIM` e execute o comando com uma nova senha
segura. Todas as sessões existentes dessa conta são revogadas.
**Não execute a redefinição durante uma atualização normal do servidor.**

No pipeline CI, as credenciais utilizadas são exclusivamente fictícias.
Nenhuma conta administrativa real foi criada nesta etapa.

## Limites HTTP e verificação da imagem Docker

A API Node aplica limites conservadores de conexões e tempo:
15 segundos para cabeçalhos, 30 segundos para recebimento da requisição,
5 segundos para conexões ociosas keep-alive e até 100 requisições por
conexão. Também existe um tempo de inatividade do socket de 35 segundos.
Essas medidas são apenas uma camada adicional e não substituem
rate limiting no proxy HTTPS, proteção de infraestrutura e monitoramento.

O pipeline de integração agora executa dois tipos de verificação:
1. Testa os limites HTTP e os fluxos da API com dados fictícios.
2. Constrói a mesma imagem Docker usada pela implantação e a inicializa
   temporariamente contra o PostgreSQL de testes, consultando `/ready`.
   O container de teste é encerrado e removido em seguida.

A imagem inclui os módulos de autenticação, configuração administrativa
e limites HTTP. Essas validações ocorrem somente no GitHub Actions;
não há conexão com o banco ou servidor de produção.

## Proteção do repositório contra arquivos privados

A raiz do projeto agora contém um `.gitignore` que impede a inclusão
acidental de arquivos `.env.production`, outras configurações privadas,
backups `.dump`, exportações `.csv`, chaves `.pem`, assinaturas Android
`.jks` e artefatos de compilação. O CI testa alguns desses padrões em
cada mudança do backend.

Os modelos `.env.example` e `.env.production.example` são permitidos
porque devem conter **apenas valores fictícios**. Não substitua valores
nesses modelos por senhas verdadeiras.

**Atenção:** o `.gitignore` não apaga arquivos já versionados, não
limpa o histórico do Git e não substitui a rotação de credenciais. Caso
algum segredo tenha sido publicado, revogue-o e gere outro imediatamente;
faça também a remoção apropriada do histórico, se necessária.

## Verificação reforçada de tokens de sessão

Os tokens assinados do Nexus Play agora têm limites de tamanho e validação
estrita do formato de codificação, assinatura, versão, papel de usuário e
prazo de validade. Tokens malformados são rejeitados com falha de
autenticação, sem carregar dados ou conceder permissões.

O limite máximo aceito é de 2048 caracteres. Os tokens emitidos pelo
próprio sistema continuam compatíveis, com validade de até 8 horas.
Essa verificação não substitui proteção HTTPS, armazenamento seguro
do token no cliente ou o controle de sessões no banco. Testes de
regressão estão em `backend/auth-hardening.test.mjs`.

## Primeiro administrador no servidor publicado — sem senha no comando

Depois de executar a implantação controlada e confirmar que o contêiner
`api` está funcionando, no terminal privado do **servidor Linux**, entre
no diretório `backend` e execute:

```bash
bash create-admin-prod.sh
```

O procedimento verifica a configuração de produção e solicita o nome
do administrador e uma senha (digitada sem aparecer na tela). Ele
envia a senha ao programa no contêiner **somente pela entrada padrão**,
sem passá-la como argumento de `docker`, incluir em URL, registrar no
repositório nem colocá-la em `.env.production`. A API e o banco não
precisam expor portas para essa operação. Ele exige terminal interativo,
não servindo para execução automática em GitHub Actions.

Se o administrador já existir, a execução comum é recusada. Uma
redefinição intencional, que revoga as sessões atuais, requer:

```bash
CONFIRM_ADMIN_PASSWORD_RESET=SIM bash create-admin-prod.sh
```

Use somente quando necessário e com acesso controlado ao servidor. Não
coloque senhas no histórico de comandos ou em mensagens. Antes de usar,
confirme backup externo e HTTPS; depois faça login no painel real.

A imagem Docker de produção contém o módulo `bootstrap-admin.mjs`,
que aceita `NEXUS_ADMIN_PASSWORD_STDIN=1` apenas quando solicitado.
O pipeline CI testa criação, bloqueio contra repetição e redefinição
usando exclusivamente PostgreSQL e credenciais descartáveis de teste.
Nenhum administrador real foi criado nesta conversa.
