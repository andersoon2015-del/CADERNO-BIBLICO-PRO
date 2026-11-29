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
   Reexecutar este comando atualiza a senha da mesma conta admin.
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
