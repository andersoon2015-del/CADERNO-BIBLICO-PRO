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
