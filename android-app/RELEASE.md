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
