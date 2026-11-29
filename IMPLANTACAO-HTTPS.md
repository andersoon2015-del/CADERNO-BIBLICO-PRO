# Nexus Play — modelo de hospedagem HTTPS (não implantado)

Esta configuração **não coloca o sistema no ar sozinha**. Requer VPS/servidor próprio, domínio, DNS, portas liberadas e credenciais definidas exclusivamente pelo operador. **Não use com clientes reais antes de revisar segurança, backups e licenças de conteúdo.**

## Estrutura

- Caddy é o único serviço com portas públicas (80 e 443), para emissão/renovação automática do certificado TLS
- `https://SEU_DOMINIO/` abre o painel
- `https://SEU_DOMINIO/api/health/ready` consulta a saúde do backend
- `https://SEU_DOMINIO/api/auth/login` autentica os clientes e administradores
- PostgreSQL e API **não** publicam portas diretamente
- O aplicativo Android deve ser compilado com `api_base_url=https://SEU_DOMINIO/api`, quando houver servidor real

## Pré-requisitos e preparação

1. Tenha um domínio seu, que permita criar um registro DNS A/AAAA apontando para o IP de uma VPS.
2. Configure DNS para o domínio e confirme que as portas TCP 80/443 chegam ao servidor; HTTPS automático depende disso.
3. Instale Docker Engine e Docker Compose na VPS com atualizações de segurança.
4. Copie `.env.production.example` para `.env` **somente no servidor**. Defina `NEXUS_DOMAIN` (apenas host, sem https), `TLS_CONTACT_EMAIL`, `POSTGRES_PASSWORD`, `JWT_SECRET`, `ADMIN_USERNAME`, `ADMIN_PASSWORD`. Configure segredos fortes, não reutilizados.
5. Faça o backup de qualquer banco existente antes de alterar serviços. Não reutilize um banco de testes com dados reais.
6. Antes de subir, valide as variáveis no servidor com `node --env-file=.env deploy/preflight.mjs`. Esse comando não imprime segredos, não acessa a rede e bloqueia valores de exemplo.
7. Revise `docker compose -f compose.production.yml config` sem compartilhar sua saída, pois ela pode conter segredos.
8. Inicie somente depois de estar pronto para tornar a aplicação acessível: `docker compose -f compose.production.yml up -d --build`.
9. Crie o administrador: `docker compose -f compose.production.yml exec api node src/seed-admin.mjs`.
10. Teste o painel em `https://SEU_DOMINIO/` e o endpoint `https://SEU_DOMINIO/api/health/ready`.
11. Compile o APK com a opção `api_base_url=https://SEU_DOMINIO/api` no fluxo **Compilar APK Android TV (teste)**, usando a branch de testes. Esse APK ainda é debug.

## Limitações importantes

- **Não foi feita implantação em uma VPS** e não existe domínio configurado por este arquivo.
- A execução de `seed-admin` atualiza a senha administrativa do usuário configurado: não execute sem intenção.
- A política atual de sessões/streams, os fluxos de login, a gestão de permissões e os logs ainda requerem revisão antes de comercialização.
- Configure backup automático criptografado, teste de restauração, firewall, atualizações, limites de requisição e monitoramento.
- A configuração usa uma única origem para painel e API; CORS aceita apenas o domínio do painel.
- Evite divulgar credenciais, dados financeiros e endereços de streams. Publique apenas conteúdo com direito de distribuição.
- Certificados TLS automáticos dependem de DNS válido, acesso pela internet e ambiente externo compatível.
