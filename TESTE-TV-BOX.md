# Nexus Play — roteiro para testar em Android TV / TV Box

Este roteiro é para homologação, **não** para publicação comercial. Use uma TV Box de teste, rede confiável e apenas canais ou arquivos para os quais você tenha autorização de distribuição.

## 1. Ambiente necessário

- Um computador com Android SDK Platform Tools (`adb`), a TV Box com depuração habilitada e autorização de conexão USB/rede.
- Um servidor **HTTPS real** com certificado válido, apontando para a API Nexus Play pelo prefixo `/api`.
- Um usuário de teste com assinatura válida, criado no painel administrativo.
- Uma mídia HLS ou DASH de teste autorizada. A URL deve funcionar no aparelho e ter certificado válido.

A opção padrão `http://10.0.2.2:4000` é **exclusiva do emulador Android**; não use essa URL em TV Box real.

## 2. Gerar o APK para testes no aparelho

No diretório `android-app`, com Java 17, Gradle 8.9 e SDK Android instalados:

```bash
gradle --no-daemon assembleDebug "-PnexusApiBaseUrl=https://seu-dominio.com/api"
```

O APK será `android-app/app/build/outputs/apk/debug/app-debug.apk`. Troque `seu-dominio.com` pelo seu domínio HTTPS real. O artefato é **debug**, com assinatura de teste: não distribuir a clientes.

Outra opção: no GitHub Actions, execute **Compilar APK Android TV (teste)** manualmente e preencha `api_base_url` com seu endereço HTTPS. Baixe o artefato do run; ele expira após o período de retenção.

## 3. Instalar com ADB

Conecte o dispositivo ao computador por USB ou rede local, seguindo as instruções do fabricante. No terminal:

```bash
adb devices
adb install -r android-app/app/build/outputs/apk/debug/app-debug.apk
adb shell monkey -p com.nexusplay.tv 1
```

Nunca habilite depuração em rede aberta ou publique a porta ADB na internet. Desative a depuração ao terminar.

## 4. Checklist de homologação no aparelho

1. Abra o aplicativo e confirme que o login autentica pela API HTTPS, usando **apenas a conta de teste**.
2. Confira a tela inicial cinematográfica com **TV ao vivo, Filmes, Séries e Animes**, sem substituição por catálogo de streaming.
3. Abra cada categoria, navegue com as setas do controle e volte à tela inicial.
4. Inicie um conteúdo de teste licenciado e confirme áudio, vídeo, pausa e retorno ao menu. Este passo precisa ser verificado fisicamente: o CI não testa decodificação de vídeo real.
5. No painel, confira as sessões ativas do usuário, encerre a sessão e veja se o aplicativo interrompe a reprodução após a próxima verificação de autorização.
6. Tente abrir uma quarta tela com a mesma conta: o limite é de três sessões distintas.
7. Oculte a mídia no painel e confirme que a API recusa novas reproduções.
8. Teste desconexão e bloqueio do cliente, verificando a impossibilidade de novo login.
9. Após os testes, remova a conta de homologação e desative a depuração no aparelho.

## 5. Limitações e próxima fase

- **URLs externas já entregues** não podem ser revogadas pelo backend, sem um gateway/origem de mídia com controle de acesso.
- A compilação debug permite HTTP para testes locais; uma **release** deve exigir HTTPS e precisa de assinatura privada protegida antes de ser entregue comercialmente.
- A aplicação ainda precisa de testes reais em TV Box de fabricantes diferentes, especialmente foco do controle remoto, resolução, formatos HLS/DASH e estabilidade em redes lentas.
- Não salve senhas, chaves privadas ou arquivos `keystore` no GitHub. O processo de assinatura comercial deverá usar segredos protegidos.

O teste do ambiente Docker/PostgreSQL/Nginx no GitHub valida as rotas e autenticação, mas **não substitui** o teste de reprodução em hardware físico.
