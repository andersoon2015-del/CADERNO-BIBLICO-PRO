# Nexus Play — Comece aqui (beta 0.2.0)

Este é o caminho mais curto para **abrir o painel real e conectar um APK de teste**. O painel da Vercel é apenas uma prévia com dados fictícios; não é o servidor da TV Box.

**Situação:** código de aplicativo, API e painel implementado. A publicação comercial ainda requer hospedagem HTTPS, segredos, banco, assinatura do APK e testes físicos. Pagamentos e renovações **continuam manuais**.

## 1. Verificar a versão beta de uma vez

Abra [Validar Nexus Play Beta](https://github.com/andersoon2015-del/NEXUS-PLAY/actions/workflows/beta-acceptance.yml), escolha **Run workflow** e confira o job **Resultado consolidado beta**.

O fluxo testa:
- API, painel, autenticação, PostgreSQL, finanças e restauração em um ambiente de CI fictício;
- compilação do APK debug instalável para teste;
- compilação técnica do release HTTPS **sem assinatura**, que **não** é um aplicativo comercial.

Se o fluxo passar, abra o job **Compilar APK instalável de teste**, acesse a execução chamada pelo workflow e baixe o artefato `nexus-play-android-tv-debug`. Os artefatos exigem acesso ao GitHub e expiram conforme o prazo configurado no fluxo.

**Aprovação no CI não prova que a TV Box física, o domínio público ou as transmissões funcionarão.**

## 2. Abrir o painel REAL no computador Windows

Pré-requisitos: **Docker Desktop aberto** e conexão à internet para baixar as imagens.

1. No GitHub, baixe o projeto em **Code → Download ZIP** e extraia.
2. Abra a pasta extraída e execute com **dois cliques** o arquivo **`INICIAR-PAINEL-WINDOWS.cmd`**, na raiz do projeto.
3. O script liga o PostgreSQL e a API pelo Docker e tenta abrir o navegador automaticamente.
4. Na primeira execução, escolha usuário e senha de administrador (12 caracteres ou mais).
5. Quando a API e o banco estiverem prontos, o script abrirá **automaticamente o painel real no navegador**. Se não abrir, acesse no **mesmo computador**: <http://localhost:4000/admin>.
6. Nas próximas inicializações, o script **preserva o administrador existente**; use seu login anterior.
7. Para encerrar com segurança, use **`PARAR-PAINEL-WINDOWS.cmd`**. O volume do banco é preservado; não utilize `docker compose down -v`.

Como alternativa à abertura por dois cliques, é possível iniciar pelo PowerShell na pasta `backend` com `powershell -ExecutionPolicy Bypass -File .\\start-local.ps1`.

Se o painel não abrir, confira se o Docker Desktop iniciou e consulte `docker compose logs api` dentro de `backend`. Não confunda `localhost` com um endereço acessível pela internet.

## 3. Testar um usuário e a TV Box

No painel real, crie **somente contas fictícias de teste**, cadastre um plano, atribua-o ao usuário e configure a validade manualmente. Cadastre um conteúdo de teste autorizado, com **URL HTTPS válida**, e marque como publicado. Cadastros sem URL aparecem no catálogo, mas não reproduzem.

O APK debug pode ser instalado num emulador Android TV ou numa TV Box compatível.

- **Emulador no mesmo PC:** use `http://10.0.2.2:4000`.
- **TV Box na mesma rede privada:** feche a execução local anterior, inicie o script com `-EnableLanTest`, leia os avisos e confirme com `SIM`. Descubra o endereço IPv4 do PC via `ipconfig` e informe `http://IP-DO-PC:4000` no APK debug. Ajuste o firewall somente para a rede privada, se necessário.
- No APK, use **Testar conexão com o servidor** antes do login. Depois entre com a conta fictícia de cliente, **não** com a conta administrativa.

**Atenção:** HTTP em LAN não criptografa as credenciais. Este caminho serve apenas a testes com contas fictícias, em rede privada confiável. **Nunca** exponha a porta 4000 à internet nem use senhas reais nesse modo.

## 4. Teste rápido de ponta a ponta

1. No painel, publique um canal ou vídeo de teste autorizado.
2. Na TV Box, entre com o usuário fictício e abra TV ao vivo, Filmes, Séries ou Animes.
3. Confira que o conteúdo aparece na categoria correspondente.
4. Abra o vídeo e teste Pausar, Reproduzir, Voltar e Tentar novamente em caso de erro.
5. Altere o título no painel, volte à categoria no APK e confirme a atualização.
6. Cadastre um pagamento manual de teste, confirme-o no painel e confira o histórico. **Nenhuma cobrança é automática**.
7. Despublique o conteúdo: ao atualizar o catálogo ele deve desaparecer.

Para a verificação detalhada do controle remoto, consulte [TV_BOX_TEST_CHECKLIST.md](../android-app/TV_BOX_TEST_CHECKLIST.md).

## 5. Diagnóstico autenticado do painel (sem alterar clientes)

Depois de iniciar a API e criar o administrador, você pode testar **login, clientes, planos, catálogo, pagamentos, renovações e resumo financeiro** com uma única verificação somente leitura. Ela faz requisições autenticadas, mas **não cria, altera ou exclui dados**.

No PowerShell do Windows, dentro de `backend`, execute:

```powershell
$env:NEXUS_SMOKE_BASE_URL='http://127.0.0.1:4000'
$env:NEXUS_SMOKE_ALLOW_LOCAL='SIM'
$env:NEXUS_SMOKE_ADMIN_USERNAME=Read-Host 'Login do administrador'
$senha=Read-Host 'Senha do administrador' -AsSecureString
$ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($senha)
try { $env:NEXUS_SMOKE_ADMIN_PASSWORD=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
try { node smoke-admin.mjs }
finally {
  Remove-Item Env:NEXUS_SMOKE_ADMIN_PASSWORD -ErrorAction SilentlyContinue
  Remove-Item Env:NEXUS_SMOKE_ADMIN_USERNAME -ErrorAction SilentlyContinue
  Remove-Item Env:NEXUS_SMOKE_ALLOW_LOCAL -ErrorAction SilentlyContinue
  Remove-Item Env:NEXUS_SMOKE_BASE_URL -ErrorAction SilentlyContinue
}
```

Exige **Node.js 20 ou superior no Windows**. Para produção, use `NEXUS_SMOKE_BASE_URL=https://SEU-DOMINIO-REAL` sem a variável `NEXUS_SMOKE_ALLOW_LOCAL`. Nunca execute o diagnóstico em HTTP remoto, nem compartilhe a senha no chat. O CI já testa esse diagnóstico com credenciais fictícias.

## 6. Para funcionar na internet e ser comercializado

Ainda serão necessários:
- um servidor e um domínio/subdomínio público com HTTPS válido para a API;
- PostgreSQL persistente com backups externos criptografados, restauração testada, monitoramento e controles de segurança;
- uma conta administrativa inicial criada de forma segura, sem publicar senhas ou segredos;
- URLs de vídeo com direito de distribuição e proteção na origem;
- testes em TV Box real, incluindo login, favoritos, vídeo, pagamento manual e encerramento de sessão;
- compilação do APK release com o **domínio real** e assinatura privada Android.

A referência para um servidor Linux está em [backend/README.md](../backend/README.md), [deploy-prod.sh](../backend/deploy-prod.sh) e [android-app/RELEASE.md](../android-app/RELEASE.md). O processo de [geração de APK assinado](https://github.com/andersoon2015-del/NEXUS-PLAY/actions/workflows/android-signed-release.yml) exige domínio HTTPS real, confirmação explícita de prontidão e secrets privados de assinatura; ele não foi executado sem essas configurações. **Não use o domínio de exemplo da compilação de CI** nem compartilhe o APK debug como produto comercial.

Sem acesso ao servidor, domínio e credenciais de infraestrutura, não é possível realizar a implantação comercial completa a partir do repositório sozinho.
