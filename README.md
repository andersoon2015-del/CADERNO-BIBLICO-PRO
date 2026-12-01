# NEXUS PLAY

Aplicativo Android TV de demonstração e painel administrativo web para
gerenciamento de clientes e de conteúdos de distribuição autorizada.

**Estado:** projeto em desenvolvimento. O código do backend é validado por CI;
não há servidor público de produção, nem conteúdo real incluído, nem APK
comercial assinado. **Pagamentos e renovações são exclusivamente manuais.**

## Caminho mais rápido para testar a beta

**[COMECE AQUI: painel real no Windows + APK na TV Box](docs/COMECE_AQUI.md)**

**[Validação beta completa (API, banco, painel e compilação Android)](https://github.com/andersoon2015-del/NEXUS-PLAY/actions/workflows/beta-acceptance.yml)**

A versão do APK de avaliação está identificada como **0.2.0-beta.1**. O fluxo beta reúne os testes existentes e disponibiliza o APK debug pela execução Android. O painel de demonstração online é **fictício e independente do backend**. Teste com dados fictícios primeiro.

### Abrir painel de verdade com dois cliques (Windows)

Com **Docker Desktop instalado e aberto**, baixe o ZIP do projeto, extraia e clique duas vezes em **`INICIAR-PAINEL-WINDOWS.cmd`**. Na primeira execução escolha login e senha do administrador. Após iniciar a API, o navegador abrirá `http://localhost:4000/admin`. Para encerrar **sem apagar o banco**, use **`PARAR-PAINEL-WINDOWS.cmd`**.

Esses atalhos são apenas para **teste local com dados fictícios**. Não colocam o servidor na internet e não substituem a configuração HTTPS de produção.

## Quero ver como funciona

### Demonstração publicada na internet
A demonstração **independente do backend** está publicada na Vercel:
[**Abrir painel fictício online**](https://nexus-play-painel-demonstracao.vercel.app/).

O conteúdo dessa página contém somente exemplos e simulações. A hospedagem
informou status `READY`, mas isso não significa que a API de clientes ou
pagamentos reais esteja na internet. A demonstração é mantida em um
projeto Vercel separado; mudanças futuras em `docs/index.html` do GitHub
**não são publicadas automaticamente** nesse projeto.

### 1. Prévia navegável do painel (sem servidor)

O arquivo [docs/index.html](docs/index.html) funciona no navegador sem
login e contém **somente dados fictícios**. Use-o para conhecer
o painel de clientes, planos, pagamentos manuais, relatórios e visual
representativo da TV. Ele não acessa o banco do projeto e não cobra ninguém.

GitHub Pages: depois de ativar **Settings → Pages → Build and deployment →
Source: GitHub Actions**, execute em **Actions** o fluxo
"Publicar demonstração Nexus Play (sem dados reais)".
A URL prevista para a demonstração será
`https://andersoon2015-del.github.io/NEXUS-PLAY/`.
**Essa URL só deve ser usada após a publicação obter status Success.**
O token da automação do GitHub não tem permissão para habilitar Pages sozinho;
por isso é necessário ativar a opção no repositório uma única vez.

### 2. Abrir o painel VERDADEIRO no Windows

1. Instale e inicie o **Docker Desktop**.
2. Baixe este repositório e entre na pasta `backend` pelo PowerShell.
3. Execute `powershell -ExecutionPolicy Bypass -File .\start-local.ps1`.
4. Siga as instruções para criar usuário e senha de administrador.
5. Acesse `http://localhost:4000/admin` no **mesmo computador**.

**Teste opcional numa TV Box na mesma rede, só com contas fictícias:** 
na pasta `backend`, execute
`powershell -ExecutionPolicy Bypass -File .\\start-local.ps1 -EnableLanTest`.
O script exigirá que você escreva **SIM** para liberar temporariamente
a API nas interfaces locais. Verifique o IPv4 do computador com `ipconfig`
e informe no campo Endereço da API do APK **debug**:
`http://IP-DO-COMPUTADOR:4000`. Pode ser necessário autorizar a porta
4000 somente na rede privada pelo firewall do Windows. **HTTP nesse modo
não criptografa senhas; não use contas reais, redes públicas nem configure
redirecionamento de porta no roteador.** Para retornar ao acesso restrito,
execute `start-local.ps1` sem `-EnableLanTest` (o script reconfigura a
publicação da porta). Para produção use HTTPS com domínio.

A aplicação real usa PostgreSQL, API HTTP local e sessão de administrador.
`localhost` não é um site público. O script foi preparado para Windows,
mas o ambiente Windows/Docker ainda requer teste num computador real.
A implantação pública exige domínio e HTTPS.

### 3. Testar o aplicativo Android TV

Os fluxos de build estão em **Actions**:
- [APK de teste (debug)](https://github.com/andersoon2015-del/NEXUS-PLAY/actions/workflows/android-tv-debug.yml);
- [Validação release (não assinada)](https://github.com/andersoon2015-del/NEXUS-PLAY/actions/workflows/android-release-check.yml).

Abra uma execução concluída com sucesso e baixe o artefato
`nexus-play-android-tv-debug`. Os APKs debug são apenas para testes,
não para distribuir comercialmente.

A versão debug inclui **Explorar demonstração**, sem acesso a vídeos
reais, e um campo de **Endereço da API (teste)** na tela de login.
Para emulador Android use `http://10.0.2.2:4000`; para testar outra
máquina/TV Box, use um endereço HTTPS de teste acessível ao dispositivo.
O Compose local liga a API apenas ao próprio computador por padrão,
e portanto **não** é acessível por outras TVs sem uma configuração
de rede/proxy própria. Não exponha credenciais administrativas por HTTP
aberto na rede nem publique a porta 4000 na internet.

A tela inicial aprovada do app contém quatro botões grandes:
**TV ao vivo, Filmes, Séries, Animes**, fundo cinematográfico com
projetor, rolos de filme, película e pipoca.


### Verificar a conexão da TV Box antes de entrar

Nas compilações atuais do APK **debug**, o login inclui o botão
**Testar conexão com o servidor**. Ele consulta `/ready` e mostra se
a API e o PostgreSQL respondem. O botão não faz login, não modifica
clientes e não confirma pagamentos. Se mostrar erro, confira se o
servidor está ligado e se a TV Box está conectada à rede correta.
A versão de produção continua exigindo HTTPS e não disponibiliza
a edição livre do endereço do servidor.

## Funções existentes
- Autenticação e permissões de administrador/cliente;
- Gestão de clientes, vencimentos, planos e senhas;
- Renovação de acesso e lançamentos financeiros **manuais**;
- Histórico de pagamentos e renovações;
- Catálogo de conteúdos autorizados e favoritos;
- Reprodução autorizada via API e Media3 no Android;
- Dashboard com filtros, relatórios CSV e indicadores;
- Backups manuais e teste de restauração em CI;
- Docker, PostgreSQL e configuração de referência HTTPS com Caddy.

## Pendente antes do uso comercial
- Hospedagem HTTPS real e banco de produção;
- Backup externo, monitoramento, auditoria e testes de recuperação;
- Revisão de segurança e testes completos em TV Box real;
- Conteúdos com licença de distribuição;
- APK de produção devidamente assinado;
- Testes operacionais e administrativos.

Veja [backend/README.md](backend/README.md) e
[android-app/RELEASE.md](android-app/RELEASE.md) para instruções técnicas.
