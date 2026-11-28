# Nexus Play — Integração inicial de painel e API

Este pacote adiciona uma **primeira base funcional** de API PostgreSQL e painel administrativo ao repositório Android existente. **Não é ainda o sistema comercial completo.** O aplicativo Android e sua tela cinematográfica não foram alterados.

## Executar no computador
1. Instale Node.js 22+ e Docker Desktop.
2. Na raiz, rode `docker compose up -d`.
3. Copie `backend/.env.example` para `backend/.env`, configure um JWT_SECRET aleatório (32+ caracteres) e uma senha ADMIN_PASSWORD de pelo menos 12 caracteres. Não envie o .env ao Git.
4. Em `backend`, execute `npm install`, `npm run db:migrate`, `npm run seed:admin` e `npm run dev`.
5. Em `admin-web`, execute `npm install` e `npm run dev`. Acesse `http://localhost:5173`.

A rota `http://localhost:4000/health` verifica se a API está de pé.

## Limitações importantes
- O APK compilado para celular usa, por padrão, `http://10.0.2.2:4000`, que funciona apenas no emulador Android. Um celular físico precisa de API acessível em endereço HTTPS.
- Há login, catálogo publicado, cadastro de clientes, bloqueio, vencimento, cadastro de conteúdos e resumo de administração. **Faltam ainda** importação M3U, pagamentos, EPG, favoritos, controle de três telas e autorização de reprodução nesta API inicial.
- O login do cliente expira de acordo com o vencimento informado. O painel não deve ser colocado na internet sem HTTPS, backups, monitoramento e revisão de segurança.
- A URL do stream não é exposta pelo endpoint de catálogo. Ainda não foi implementada a rota protegida para reproduzir os vídeos.
- Não existe credencial de administrador predefinida: crie-a pelo comando de seed.
- Utilize somente mídias com direitos de uso e distribuição.
- Não há testes de integração executados com PostgreSQL e Android em dispositivo físico. Faça-os antes de usar comercialmente.
