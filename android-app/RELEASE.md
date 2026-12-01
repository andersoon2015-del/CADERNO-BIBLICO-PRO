# Nexus Play — Android: testes e produção

## APK de teste (debug)

O workflow `.github/workflows/android-tv-debug.yml` compila `assembleDebug` automaticamente.
Ele usa `http://10.0.2.2:4000` (emulador Android) como API padrão.
Para outro ambiente, passe `-PnexusApiBaseUrl=http://endereco-do-servidor:4000`.
O uso de HTTP é permitido somente na variante debug.

## APK de produção (release)

É necessário um backend público com TLS/HTTPS e um domínio válido.
Exemplo de compilação: `gradle assembleRelease -PnexusReleaseApiBaseUrl=https://api.seudominio.com`.
Sem essa propriedade, a compilação release é recusada.
HTTP, localhost e endereços locais conhecidos também são recusados para release.
A variante release não autoriza tráfego HTTP sem criptografia.

**Assinatura:** o APK de release gerado por esse comando ainda não é assinado.
É necessário configurar uma chave Android de produção antes de distribuir o aplicativo.
Não inclua a chave, senhas ou arquivos `.jks` no repositório Git.

## Geração de APK assinado pelo GitHub (quando a produção estiver pronta)

Fluxo manual: [Gerar APK Android TV assinado](https://github.com/andersoon2015-del/NEXUS-PLAY/actions/workflows/android-signed-release.yml).

**Não execute antes de configurar domínio HTTPS real, banco, backups, conteúdo autorizado, testes físicos e autenticação.** É proibido copiar chaves ou senhas para arquivos versionados, mensagens de chat ou logs.

Antes da primeira assinatura, crie e guarde uma **chave Android privada própria** em local seguro, com cópia de recuperação. Cadastre no repositório em **Settings → Secrets and variables → Actions → Repository secrets**:

- `NEXUS_ANDROID_KEYSTORE_BASE64`: conteúdo binário do seu arquivo keystore codificado em Base64, em uma única linha;
- `NEXUS_ANDROID_KEYSTORE_PASSWORD`: senha do keystore;
- `NEXUS_ANDROID_KEY_ALIAS`: apelido da chave dentro do keystore;
- `NEXUS_ANDROID_KEY_PASSWORD`: senha da chave (pode ser diferente da senha do keystore).

No Windows PowerShell, para gerar a string Base64 **localmente**, sem enviar o arquivo ao Git, use:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\\pasta-privada\\minha-chave.jks"))
```

Insira o resultado **somente** no campo do secret apropriado no GitHub. Não coloque a chave, sua senha nem a string Base64 no chat ou no repositório.

Depois, execute o fluxo manual com a **URL de origem HTTPS verdadeira** e confirme a prontidão operacional. O processo compila, alinha, assina e verifica o APK; se faltarem secrets, falhará sem gerar um falso APK de produção. O arquivo assinado aparece como artefato na execução por prazo limitado. **Compilar e assinar não substitui teste no dispositivo nem autorização legal para distribuir conteúdo.**

## Validação pendente

- Confirmar conclusão do workflow de debug no GitHub Actions.
- Configurar endereço público HTTPS para a API e testar autenticação/catálogo/reprodução.
- Preparar assinatura oficial de release e validar instalação em uma TV Box real.
- Conferir a disponibilidade do backend e painel administrativo em repositório ou hospedagem próprios.

A arte e as áreas de toque da tela inicial cinematográfica não foram modificadas.
## Verificação automática

O workflow `.github/workflows/android-release-check.yml` testa `assembleRelease` com
`https://example.com` como endereço de API *somente para verificar a compilação*.
Esse endereço não corresponde ao backend Nexus Play e não funciona para login ou streaming.
O APK release desse workflow é propositalmente não assinado e não é disponibilizado para download.
Isso é diferente da compilação debug, cujo artefato pode ser instalado para testes.
