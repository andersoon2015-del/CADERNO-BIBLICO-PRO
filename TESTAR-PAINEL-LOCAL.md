# Nexus Play — Testar painel + API + banco no mesmo computador

O ambiente `compose.staging.yml` é **local e não público**. Expõe apenas o painel
em `http://127.0.0.1:8080`. O PostgreSQL e a API não possuem portas públicas no host.

## Pré-requisitos
Docker Desktop / Docker Compose instalados. Certifique-se de que a porta 8080 está livre.

1. Na raiz do repositório, copie `.env.staging.example` para `.env`.
2. Substitua **todas** as credenciais de exemplo. Crie `JWT_SECRET` aleatório com pelo menos 32 caracteres e senha do administrador de no mínimo 12 caracteres. Nunca envie `.env` ao Git.
3. A senha PostgreSQL pode conter caracteres especiais: ela passa para o driver via `PGPASSWORD`, não em uma URL.
4. Execute `docker compose -f compose.staging.yml up -d --build`.
5. Na primeira execução, crie a conta administrativa **uma única vez**:
   `docker compose -f compose.staging.yml exec api node src/seed-admin.mjs`.
6. Abra `http://127.0.0.1:8080`, entre com `ADMIN_USERNAME` e `ADMIN_PASSWORD` e cadastre um cliente de teste.
7. Consulte `http://127.0.0.1:8080/api/health/ready` e confirme `{"ready":true}`.

### Operações úteis
- Ver logs: `docker compose -f compose.staging.yml logs -f api`.
- Reiniciar: `docker compose -f compose.staging.yml restart`.
- Parar sem apagar os dados: `docker compose -f compose.staging.yml down`.
- **Atenção:** `docker compose -f compose.staging.yml down -v` apaga o volume do banco. Faça backups antes de usar com dados reais.

### Restrições
- A API é acessada pelo navegador na rota `/api` do painel através do Nginx.
- Não use o endereço `127.0.0.1` num celular para acessar o computador; cada dispositivo tem seu próprio endereço local.
- Essa configuração **não** torna o APK conectado à API; para celular físico será necessário um servidor HTTPS e gerar um APK com `api_base_url`.
- Não exponha `8080` diretamente à internet. Para hospedagem pública, use TLS, domínio, backups e revisão de segurança. Não há pagamento automático.
- Use somente conteúdo autorizado para distribuição.

### Backup do banco
- No Linux/macOS: `bash scripts/backup-staging.sh` salva um arquivo `.dump` em `backups/` (não enviado ao Git).
- Consulte `BACKUP-BANCO.md` antes de restaurar. O teste descrito não modifica o banco existente.
