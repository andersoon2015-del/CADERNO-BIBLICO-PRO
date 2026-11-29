# Nexus Play — Integração inicial de painel e API

Este pacote adiciona uma **primeira base funcional** de API PostgreSQL e painel administrativo ao repositório Android existente. **Não é ainda o sistema comercial completo.** O aplicativo Android e sua tela cinematográfica não foram alterados.

## Executar no computador
1. Instale Node.js 22+ e Docker Desktop.
2. Na raiz, rode `docker compose up -d`.
3. Copie `backend/.env.example` para `backend/.env`, configure um JWT_SECRET aleatório (32+ caracteres) e uma senha ADMIN_PASSWORD de pelo menos 12 caracteres. Não envie o .env ao Git.
4. Em `backend`, execute `npm install`, `npm run db:migrate`, `npm run seed:admin` e `npm run dev`.
5. Em `admin-web`, execute `npm install` e `npm run dev`. Acesse `http://localhost:5173`.

A rota `http://localhost:4000/health` verifica se a API está de pé.

## Reprodução e limite de telas
- O Android envia `POST /playback/start` com `content_id` e `device_id`; a API autoriza até três sessões ativas por cliente, retornando `session_id` e `stream_url` quando autorizado.
- A cada 30 segundos, o Android envia `POST /playback/:id/heartbeat`; sessões sem atividade há mais de 90 segundos deixam de contar no limite.
- Ao sair do player, o Android tenta encerrar usando `POST /playback/:id/stop`.
- O painel permite consultar e desconectar reproduções ativas pela seção **Clientes → Ver telas**.
- Migração adicional: `backend/sql/002_playback.sql`. Execute `npm run db:migrate` após atualizar os arquivos.
- Os testes unitários de limite e URLs estão em `backend/test/playback-policy.test.mjs`; GitHub Actions verifica testes, migração, inicialização da API e compilação da interface web.
- O sistema ainda usa a URL de mídia fornecida no servidor; para um serviço comercial, é recomendável proteger a distribuição do conteúdo com URLs temporárias ou um gateway apropriado.

## Limitações importantes
- O APK compilado para celular usa, por padrão, `http://10.0.2.2:4000`, que funciona apenas no emulador Android. Um celular físico precisa de API acessível em endereço HTTPS.
- Há login, catálogo publicado, cadastro de clientes, bloqueio, vencimento, cadastro de conteúdos e resumo de administração. **Faltam ainda** importação M3U, pagamentos, EPG, favoritos e proteção avançada dos links. Controle básico de três telas e autorização de início de reprodução já foram adicionados.
- O login do cliente expira de acordo com o vencimento informado. O painel não deve ser colocado na internet sem HTTPS, backups, monitoramento e revisão de segurança.
- A URL do stream não é exposta pelo endpoint de catálogo. Ainda não foi implementada a rota protegida para reproduzir os vídeos.
- Não existe credencial de administrador predefinida: crie-a pelo comando de seed.
- Utilize somente mídias com direitos de uso e distribuição.
- Não há testes de integração executados com PostgreSQL e Android em dispositivo físico. Faça-os antes de usar comercialmente.

## Importação M3U (primeira versão)
- No painel, a seção **Importações** permite selecionar um arquivo local ou colar uma lista M3U.
- Prévia mostra até 100 itens e resume duplicados, links inválidos e itens sem categoria.
- Classifica por grupo declarado. Itens incertos não são classificados como TV automaticamente.
- Itens indefinidos são ignorados por padrão; o administrador pode decidir uma categoria para eles.
- Publicação acontece somente após o administrador marcar a opção e confirmar a importação.
- Não há download remoto de listas, nem integração Xtream ou leitura de EPG nesta versão.
- A nova migração SQL é 003_imports.sql. Execute npm run db:migrate para aplicá-la.

## Guia de programação EPG (XMLTV)
- A aba **Guia EPG** importa um arquivo XMLTV local ou texto colado, com prévia e confirmação. Limite inicial: 1 MB / 1000 programas por envio.
- O programa atual e o próximo são associados pelo identificador `tvg-id` do canal importado. O sistema não inventa horários ou programas quando não houver correspondência.
- Os clientes ativos podem consultar `GET /epg`; o painel consulta a mesma rota.
- Importação não busca arquivos na internet e rejeita declarações DOCTYPE / ENTITY.
- Migração `004_epg.sql`, aplicar com `npm run db:migrate`.
- **Pendente:** exibir EPG na interface nativa Android TV, atualização automática programada e guia completo em grade.

## Gerenciamento de conteúdos
- O painel permite **editar título, tipo e sinopse** no mesmo espaço, e **publicar/ocultar** conteúdos cadastrados.
- Ocultar remove o conteúdo do catálogo publicado sem apagá-lo do banco; URLs de mídia não são retornadas nos resultados administrativos.
- Integração testada pelo arquivo `backend/test/content-admin-api.test.mjs` usando a API local do GitHub Actions.

## APK para celular/TV Box físicos (URL da API)
- Na aba **Actions**, abra **Compilar APK Android TV (teste)** e selecione **Run workflow** na branch apropriada.
- O campo opcional `api_base_url` aceita somente o endereço **HTTPS** da sua API hospedada, por exemplo `https://api.exemplo.com` (sem login, senha, tokens ou parâmetros secretos).
- Em branco, o APK continua apontando para `http://10.0.2.2:4000`, que só alcança a máquina de desenvolvimento no emulador Android.
- O campo altera o endereço **durante a compilação**; não inicia nem hospeda o backend. Para login em celular físico, antes é necessário colocar o backend e PostgreSQL em um servidor com HTTPS.
- **Não coloque credenciais administrativas ou links de playlists privadas nas variáveis do workflow.**
- O APK deste fluxo é debug, apenas para testes, não distribuição comercial.

## Preparação para hospedagem de testes
Esta etapa **não publica nada na internet** e não configura cobrança. O backend pode ser executado em ambiente Docker ou numa hospedagem que aceite serviços Node.js.

1. Em uma máquina local, copie `/.env.example` para `/.env` na raiz e escolha `POSTGRES_PASSWORD` forte. O Docker Compose usa essa senha e expõe o PostgreSQL somente em `127.0.0.1`.
2. Em `backend/.env`, configure `DATABASE_URL` com a **mesma senha** e o hostname correto: `localhost` se a API rodar fora do Docker no mesmo computador, ou o hostname de serviço do banco se ambos estiverem na mesma rede Docker.
3. Configure `JWT_SECRET` aleatório e `ADMIN_PASSWORD` forte; use `ADMIN_ORIGIN` com o endereço HTTPS exato do painel web, sem barra no final.
4. Execute `docker compose up -d` para o banco, `npm run db:migrate` e `npm run seed:admin` em `backend/`. Execute a API com `npm start`.
5. Consulte `/health/ready`; o retorno `{"ready":true}` confirma conexão e presença de tabelas essenciais, não a reprodução dos canais nem a validade de assinaturas.
6. Para hospedagem, defina `DATABASE_URL`, `JWT_SECRET`, `PORT`, `ADMIN_ORIGIN` e outras credenciais **no painel seguro do provedor**, nunca em arquivos enviados ao GitHub. Execute migrações antes de liberar o tráfego.
7. Publique o frontend `admin-web` separadamente com `VITE_API_BASE_URL` apontando para a URL HTTPS pública da API (sem segredos). Configure CORS com o domínio público exato do frontend.
8. Só então compile o APK com o campo `api_base_url` do GitHub Actions apontando para essa API HTTPS.

**Antes do uso comercial:** configurar domínio e TLS, backups e restauração de PostgreSQL, monitoramento, segurança de streams e revisão de autenticação. A geração de APK e os testes de CI não substituem testes em aparelhos físicos.

## Financeiro manual (primeira versão)
- A seção **Financeiro** permite registrar uma cobrança vinculada a um cliente, valor em centavos no PostgreSQL e data de vencimento.
- O administrador pode marcar a cobrança pendente como **paga** ou **cancelada**. Não é possível confirmar o mesmo pagamento duas vezes.
- O resumo mostra pendências, valores registrados e vencimentos passados. **Não há transações reais, integração Pix, banco ou gateway de pagamento nesta etapa.**
- Pagamento marcado como pago **não renova a assinatura automaticamente**; a renovação é uma ação separada do administrador, para evitar liberações indevidas.
- Migração: `backend/sql/006_payments.sql`. Execute `npm run db:migrate` no ambiente de testes antes de iniciar a API.
- O GitHub Actions testa criação, consulta, confirmação, autorização de administrador e ausência de renovação automática.

## Painel, API e PostgreSQL em um único ambiente de testes
- Foi adicionado `compose.staging.yml` para executar **os três serviços juntos** com o painel web no endereço local `http://127.0.0.1:8080`.
- A interface usa `/api` via proxy Nginx, então não depende de configurar CORS no navegador local para funcionar.
- O banco e a API ficam somente na rede interna do Docker. O acesso ao painel é limitado ao loopback local; isso **não é uma publicação na internet**.
- Consulte o passo a passo completo em `TESTAR-PAINEL-LOCAL.md`. O GitHub Actions valida a configuração e sobe o ambiente com credenciais de CI exclusivamente para testes.

## Conexão PostgreSQL sem URL no ambiente Docker
O ambiente `compose.staging.yml` passa `PGHOST`, `PGUSER`, `PGPASSWORD`, `PGDATABASE` e `PGPORT` diretamente à API. Isso evita falhas quando a senha local contém caracteres como `@`, `:` ou `/`. A variável `DATABASE_URL` continua disponível e tem prioridade quando configurada em uma hospedagem gerenciada.

## Histórico de auditoria financeira
- A migração `007_payment_audit.sql` cria `payment_events` para registrar criação, confirmação e cancelamento de cobranças, com o administrador e data/hora.
- O registro da operação e do histórico usa **uma única transação PostgreSQL**, evitando cobrança atualizada sem rastreio caso haja erro.
- A aba Financeiro apresenta as últimas 200 ações. O histórico é interno e acessível apenas a administradores.
- A tabela não registra transações bancárias reais e não substitui conciliação financeira ou auditoria externa.

## Troca segura de senha de clientes
- Na aba **Clientes**, o administrador pode selecionar **Trocar senha** e definir uma senha temporária de 12 a 200 caracteres.
- Migração `008_session_revocation.sql`: adiciona `token_version`. Cada alteração de senha aumenta a versão, invalidando JWTs anteriores desse cliente na próxima requisição.
- O painel não mostra nem armazena a senha em texto depois do envio; o backend guarda hash bcrypt.
- Clientes precisam entrar novamente após uma troca de senha. Este fluxo ainda não inclui recuperação automática por email, segundo fator, nem auditoria específica de redefinição.

## Senha da conta administrativa
- Em **Minha conta**, o administrador pode trocar a própria senha, informando a senha atual e confirmando a nova.
- A operação invalida as sessões anteriores via `token_version` e solicita novo login.
- O script `seed-admin.mjs` agora só cria a conta se inexistente: executá-lo novamente não substitui a senha de uma conta existente.
- Guarde acesso à infraestrutura: ainda não existe recuperação automatizada de acesso administrativo.

## Renovação controlada da assinatura
- O botão **Renovar +30 dias** agora chama a API `POST /admin/clients/:id/renew` em vez de calcular a data no navegador.
- A API soma dias a partir do vencimento futuro, ou da data atual se a assinatura já venceu, e reativa a conta. Operações simultâneas são atômicas no PostgreSQL.
- Cada renovação registra o administrador, cliente, prazo e novo vencimento na tabela `subscription_events` (`009_subscription_events.sql`).
- `GET /admin/subscriptions/audit` expõe os últimos 200 registros **apenas para administradores**.
- A renovação é manual, não gera cobrança bancária e não significa que um pagamento foi recebido. A alteração genérica de vencimento via PATCH ainda é uma operação diferente da renovação auditada.

## Alertas de vencimento no painel
- A aba **Resumo** mostra clientes ativos já vencidos e aqueles cujo vencimento ocorrerá nos próximos **sete dias**.
- A API `GET /admin/subscriptions/attention` retorna contagens e os primeiros 100 clientes ordenados por data de vencimento. Acesso restrito a administradores.
- O alerta é apenas visual no painel; **não envia mensagens automáticas** nem renova assinaturas sem ação do administrador.
- Contas bloqueadas e contas sem vencimento não aparecem nessa lista. O relatório de resumo usa contagem completa, mesmo quando a lista é limitada a 100 itens.

## Bloqueio imediato de clientes
- Ao escolher **Bloquear** na seção Clientes, a API revoga os tokens JWT antigos e encerra as sessões de reprodução registradas no PostgreSQL na mesma transação.
- Desbloquear uma conta **não recupera tokens antigos**; o cliente precisa entrar novamente. A medida evita que uma credencial emitida antes do bloqueio volte a funcionar.
- O bloqueio não interrompe o tráfego de mídia já entregue diretamente ao player por URLs externas; links de streaming com expiração/gateway ainda são necessários antes da comercialização.
- O teste `client-block-api.test.mjs` valida bloqueio, encerramento de sessões e novo login após desbloqueio.

## Verificação de integridade de tabelas essenciais
- O endpoint `/health/ready` também verifica tabelas de pagamentos, auditoria financeira, renovação de assinaturas e sessões de reprodução.
- Se faltar uma dessas tabelas, responde HTTP 503 até que as migrações sejam aplicadas, evitando um resultado de prontidão enganoso. O endpoint de prontidão não comprova que vídeos ou serviços externos estejam funcionando.

## Limite de login nos testes
- O limite de login é de **15 tentativas por 15 minutos** em execução normal. Quando o processo da API roda explicitamente com `NODE_ENV=test`, o limite é ampliado para **150** durante os testes automatizados concorrentes.
- O modelo de produção em Docker define `NODE_ENV=production`; jamais configure o servidor público como `test`.

## Revalidação atômica antes de iniciar vídeo
- A rota `POST /playback/start` agora bloqueia a linha do cliente e verifica **status, validade da assinatura e versão do token** dentro da mesma transação que reserva a sessão.
- Isso elimina uma janela de corrida na qual o cliente poderia ser bloqueado depois da checagem inicial e antes da criação da sessão.
- A API só pode interromper sessões que administra. **URLs externas diretas já entregues ao player continuam não revogáveis na origem**, exigindo gateway/licenciamento de streaming para bloqueio imediato no nível da mídia.

## Troca de mídia no mesmo aparelho
- A API agora considera `device_id` estável por instalação e, ao iniciar uma nova reprodução autorizada no mesmo aparelho, encerra a sessão anterior daquele aparelho dentro da transação.
- Trocar de canal não ocupa uma segunda tela. Três aparelhos distintos ainda podem reproduzir, mas a quarta tela retorna HTTP 409.
- A sessão substituída não aceita novos heartbeats. O identificador de aparelho declarado pelo cliente não equivale a atestado criptográfico de hardware; bloqueio forte de acesso requer controles adicionais na distribuição da mídia.

## Desconectar todas as telas de um cliente
- A seção **Clientes → Ver telas** agora oferece **Desconectar todas as telas**, com confirmação antes da ação.
- A API `POST /admin/clients/:id/sessions/stop-all` somente permite acesso administrativo, encerra todas as sessões do cliente e devolve a quantidade encerrada.
- A operação usa o mesmo bloqueio de linha em PostgreSQL que o início de reprodução, para evitar que uma nova sessão seja registrada durante a desconexão.
- O cliente não é bloqueado: ele pode começar a assistir novamente após a desconexão. Como links externos de mídia já entregues não são revogáveis por esta API, o fechamento físico imediato ainda exige controle na origem/gateway de mídia.

## Ocultar um conteúdo durante a reprodução
- Ao **ocultar** um item ou atualizar sua URL de origem no painel, o backend encerra as sessões registradas daquele conteúdo na mesma transação da alteração.
- A rota `/playback/start` usa bloqueio compartilhado na linha do conteúdo, evitando começar uma nova sessão em paralelo ao ato de ocultar.
- O heartbeat verifica que o conteúdo ainda está publicado; o Android fecha o player ao receber falha de autorização no próximo heartbeat (normalmente em até 30 segundos, conforme conexão).
- Reexibir o conteúdo não ressuscita sessões antigas: o cliente precisa iniciar uma nova reprodução.
- **Limitação:** a API não revoga a URL original entregue a um player ou aplicativo externo. Isso exige infraestrutura licenciada de mídia com controle na origem e URLs temporárias.

## Busca, filtros e páginas na lista de clientes
- Em **Clientes**, há busca literal por nome de usuário (sem interpretar `%` ou `_` como curingas), filtros **Todos, Ativos, Bloqueados, Vencidos e Vencem em 7 dias** e navegação entre páginas de 30 clientes.
- Endpoint administrativo `GET /admin/clients/search?q=&filter=&limit=&offset=` com limite máximo de 100 resultados por requisição; responde `{items,total,limit,offset}`.
- O endpoint legado `GET /admin/clients` permanece inalterado para compatibilidade com outros controles do painel.
- A busca considera clientes válidos como `active` e com assinatura no futuro; clientes ativos sem vencimento não entram em `active`, mas continuam visíveis em `all`.

## Exportar relatório de assinantes (CSV)
- Na aba **Clientes**, o botão **Exportar relatório CSV** baixa a listagem correspondente à busca e situação escolhidas, sem limitar-se à página atual.
- O arquivo usa UTF-8 com BOM, delimitador ponto e vírgula e colunas **Login, Situação, Vencimento UTC, Cadastro UTC**; não contém senhas, hashes nem URLs de transmissão.
- A rota `GET /admin/clients/export?q=&filter=` exige administrador. Respostas incluem `Cache-Control: private, no-store`.
- Para evitar arquivos gigantes e esgotamento de memória, a exportação retorna erro quando o resultado excede 5.000 clientes; nesse caso refine a pesquisa.
- Campos textuais são delimitados com aspas e valores que parecem fórmulas de planilha recebem apóstrofo inicial.

## Exportação CSV do Financeiro
- Na aba **Financeiro**, selecione situação (**todas, pendentes, pagas, canceladas ou atrasadas**) e um período opcional de vencimento para baixar o relatório em CSV.
- `GET /admin/payments/export?status=&from=&to=` é exclusivo para administrador; considera as cobranças manuais existentes no banco, com máximo de 5.000 resultados.
- O relatório contém cliente, valor em reais, situação, vencimento, data do pagamento registrado e observação. Não contém senhas nem credenciais de serviços externos.
- CSV tem delimitador ponto e vírgula, BOM UTF-8 e proteção básica contra interpretação de fórmulas ao abrir em planilhas.
- **Este relatório não comprova recebimento bancário nem realiza cobrança**: são valores marcados manualmente no painel.

## Resumo financeiro mensal por vencimento
- Em **Financeiro → Resumo mensal por vencimento**, selecione o mês (AAAA-MM) para visualizar cobranças registradas como pagas, pendentes, atrasadas e canceladas com valores e quantidades.
- `GET /admin/payments/monthly?month=AAAA-MM` retorna os totais do mês de **vencimento**, não do mês efetivo do recebimento. É exclusivo para administrador.
- O valor de **atrasados** está incluído em **pendentes**, e não deve ser somado outra vez. O mês fica disponível sem limite de quantidade de clientes, pois a agregação é feita no banco.
- O resumo depende dos lançamentos manuais feitos no Nexus Play e **não comprova depósitos, pagamentos bancários nem saldo de caixa**.

## Evolução financeira de seis meses
- A aba **Financeiro** também mostra uma tabela de seis meses consecutivos, encerrando no mês selecionado, com valores e quantidades **pagos, pendentes e atrasados** agrupados pelo mês de vencimento.
- Endpoint administrativo `GET /admin/payments/trend?month=AAAA-MM`, com soma feita no PostgreSQL, meses vazios preenchidos com zero e retorno de seis registros em ordem cronológica.
- **Atrasados são parte dos pendentes**. A visão não representa o mês em que o dinheiro entrou no caixa, nem comprova pagamentos bancários.

## Teste completo por trás do proxy de homologação
- O CI sobe **PostgreSQL + API + Nginx/painel** no Docker Compose de homologação e executa `backend/test/staging-journey.test.mjs` por `http://127.0.0.1:8080/api`.
- O teste cria cliente e mídia fictícios, faz login como cliente, consulta catálogo, inicia reprodução simulada, envia heartbeat, desconecta todas as telas e confirma o bloqueio do cliente.
- O teste não acessa nem transmite conteúdo audiovisual externo. Passar no CI **não comprova a reprodução de vídeos reais em TV Box**; isso exigirá instalação e verificação em aparelho físico com transmissão licenciada.

## Segurança de rede em versões Android
- O manifesto padrão do aplicativo estabelece `android:usesCleartextTraffic=false` para bloquear HTTP sem criptografia.
- Apenas o manifesto `src/debug/AndroidManifest.xml` reabilita HTTP em compilações **debug**, para teste no emulador local `10.0.2.2`.
- Os dois workflows Android verificam essa separação antes de compilar. APKs debug não devem ser distribuídos comercialmente; utilize HTTPS público e release assinado para produção.

## Proteção extra para gerar release Android
- A tarefa `preReleaseBuild` impede compilar uma versão release sem `-PnexusApiBaseUrl=https://dominio-publico/api`.
- O endereço da API precisa ter esquema HTTPS, host válido e não pode conter credenciais, parâmetros ou fragmentos. A compilação debug local não é afetada.
- Exemplo de build de release (ainda sem assinatura comercial configurada): `cd android-app && gradle assembleRelease -PnexusApiBaseUrl=https://play.seu-dominio.com/api`.
- Um APK release sem assinatura de distribuição não está pronto para instalação comercial; a assinatura e um servidor HTTPS verdadeiro ainda precisam ser configurados.
