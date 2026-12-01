# Nexus Play — checklist para teste na TV Box (Android TV 0.1.8)

Este checklist é para testar o APK de **debug** em aparelhos controlados
pelo responsável pelo Nexus Play. A API real ainda não está publicada.
Use somente canais e transmissões de teste autorizadas.

## Preparação
- [ ] Instalar o APK de teste da execução `Compilar APK Android TV (teste)` no GitHub Actions.
- [ ] Confirmar que a TV Box possui conexão de rede e teclado/controle D-pad funcional.
- [ ] Para testes de API local, preencher IP e porta do computador que executa o backend
      (o IP `10.0.2.2` funciona no emulador Android, não em uma TV Box física).
- [ ] Testar conexão e login com uma conta **viewer** de teste, nunca com credenciais
      administrativas nem senhas de produção.
- [ ] Somente o build debug aceita URL HTTP local; o release exige API HTTPS pública.
- [ ] No APK debug, testar **Testar conexão** com URL HTTP da rede de laboratório e com HTTPS.
- [ ] Na versão release, confirmar que **Testar conexão** e **Entrar** rejeitam URL HTTP.
- [ ] Simular desconexão durante o envio de login e confirmar que uma nova tentativa funciona sem reiniciar o app.

## Controle remoto
- [ ] Na home cinematográfica, o foco inicial deve indicar **TV ao vivo**.
- [ ] Setas D-pad devem navegar pelos quatro botões grandes: TV ao vivo, Filmes,
      Séries e Animes, preservando fundo de cinema com projetor e pipoca.
- [ ] A tecla OK deve abrir a categoria selecionada.
- [ ] Dentro do catálogo, o botão **Voltar ao início** deve iniciar selecionado
      e ser visivelmente destacado em azul-ciano.
- [ ] Voltar do catálogo deve retornar à home.
- [ ] Em **Minha conta**, o botão de voltar deve iniciar selecionado.
- [ ] No reprodutor, a tecla Voltar deve retornar ao catálogo sem encerrar
      automaticamente a conta.
- [ ] No player, navegar pelo D-pad até **Pausar** e pressionar OK: a reprodução deve pausar e o botão mudar para **Reproduzir**.
- [ ] Pressionar OK em **Reproduzir**: o vídeo deve retomar sem solicitar uma nova sessão ao servidor.
- [ ] Durante o buffer inicial, o botão deve exibir **Pausar** quando a reprodução estiver solicitada; pausar durante buffer deve mudar para **Reproduzir** sem tocar automaticamente ao terminar o buffer.
- [ ] Ao deixar e retornar ao aplicativo pelo botão Home, confirmar que o estado de reprodução continua coerente com o botão.
- [ ] Durante o buffering, apertar Home e retornar ao Nexus Play: deve retomar a reprodução se ela estava solicitada antes de sair.
- [ ] Pausar manualmente o vídeo antes de apertar Home: ao retornar, deve permanecer pausado.
- [ ] Enquanto a TV reproduz um canal de teste, alterar seu título no painel; ao voltar pelo botão **Voltar** do player, o catálogo deve atualizar o título.
- [ ] Repetir o teste usando a tecla **Voltar** do controle remoto, em vez do botão na tela.
- [ ] Despublicar conteúdo durante a reprodução de teste: ao voltar ao catálogo ele não deve continuar listado após a atualização.

## Sincronização do catálogo com o painel
- [ ] Cadastrar um canal de teste autorizado no painel sem publicar: não deve aparecer na TV Box.
- [ ] Publicar o canal no painel, voltar à tela inicial da TV e abrir **TV ao vivo**: deve aparecer sem precisar reiniciar o aplicativo.
- [ ] Alterar título/sinopse no painel, voltar ao início e entrar na categoria: devem aparecer os dados atualizados.
- [ ] Despublicar o canal no painel, voltar ao início e entrar na categoria: deve desaparecer do catálogo.
- [ ] Adicionar um favorito em outra sessão da mesma conta, abrir **Minha lista** na TV Box: deve sincronizar a lista.
- [ ] Em **Minha lista**, usar **Atualizar** e verificar se mudanças remotas aparecem.
- [ ] Desconectar o servidor e abrir uma categoria: deve surgir aviso de falha de conexão sem encerrar a sessão por erro transitório.
- [ ] Com um catálogo carregado, desconectar a rede e tocar em **Atualizar**: os itens antigos devem sumir, deve aparecer erro de rede e não uma mensagem de categoria vazia.
- [ ] Restabelecer a rede e tocar em **Atualizar**: os conteúdos publicados devem reaparecer sem refazer login.
- [ ] Com rede lenta, abrir o catálogo e confirmar aviso **Sincronizando catálogo com o servidor...**.
- [ ] Com rede desligada, confirmar cartão **Catálogo temporariamente indisponível** e botão **Tentar novamente** acessível pelo controle.
- [ ] Cadastrar conteúdo autorizado sem URL de transmissão e publicá-lo: exibir **Reprodução ainda não configurada**, sem tentar iniciar o player.
- [ ] Alternar rapidamente entre categorias durante uma consulta demorada: uma resposta cancelada não deve sobrescrever a tela atual.
- [ ] Testar no modo demonstração: os quatro botões cinematográficos e os dados fictícios devem continuar disponíveis sem servidor.

## Carregamento e erros de reprodução
- [ ] Ao iniciar um conteúdo autorizado, mostrar `Autorizando reprodução...`
      enquanto o servidor prepara a sessão.
- [ ] Ao iniciar o vídeo, exibir `Carregando vídeo...` durante buffer.
- [ ] Desligar o Wi-Fi durante reprodução autorizada: mensagem específica de falha de rede e botão **Tentar novamente**.
- [ ] Testar URL HTTPS de mídia inválida (em ambiente de teste): mensagem de transmissão indisponível, sem revelar tokens.
- [ ] Testar mídia autorizada com codec incompatível: mensagem informando dificuldade de decodificação na TV Box.
- [ ] Sair do reprodutor enquanto a autorização está em andamento: não exibir erro de autorização após o retorno ao catálogo.
- [ ] Simular falha de URL/conexão com material próprio de teste: aparece
      `Tentar novamente`, com foco inicial visível para o controle remoto.
- [ ] Pressionar OK em `Tentar novamente` permite nova tentativa.
- [ ] Após erro no player Media3, pressionar **Tentar novamente**: a TV deve solicitar nova sessão em `/playback/start` e receber uma nova URL autorizada, sem reutilizar somente o player local.
- [ ] Testar um servidor que devolve a **mesma URL** após nova autorização: o ExoPlayer deve ser recriado e o erro anterior não pode ficar preso na tela.
- [ ] Simular URL temporária que expira e depois restabelecer origem válida: nova autorização deve possibilitar a reprodução se o servidor liberar.
- [ ] Verificar que a reconexão da mesma TV Box substitui sua sessão anterior sem consumir uma vaga extra.
- [ ] Encerrar o player libera a sessão; após queda brusca de rede o backend
      deve expirar a sessão em até 90 segundos.
- [ ] Abrir e fechar o player repetidas vezes: verificar que o número de threads no processo não aumenta a cada encerramento.
- [ ] Após várias reconexões da mesma TV Box, conferir que a API não mantém sessões antigas ativas indevidamente.
- [ ] Pressionar Home do controle remoto durante a reprodução pausa o áudio/vídeo;
      ao retornar ao Nexus Play, a reprodução pode continuar se a sessão estiver válida.
- [ ] Simular expiração da sessão de vídeo com login ainda válido: deve aparecer
      a opção Tentar novamente, sem desconectar a conta inteira.
- [ ] Abrir três reproduções simultâneas para a mesma conta: a terceira deve
      mostrar mensagem de limite de duas sessões e permitir voltar ao catálogo.
- [ ] Reconectar a transmissão na mesma TV Box com a conta tendo duas TVs ativas:
      a reconexão deve substituir a sessão anterior da própria TV, sem consumir
      uma terceira vaga, e a outra TV deve continuar reproduzindo normalmente.

## Autenticação
- [ ] Senha errada mostra mensagem de credenciais inválidas, sem expor token.
- [ ] Configurar em teste uma rota de API que responda com redirecionamento (302/307) para outro domínio: o app deve rejeitar a resposta e não enviar o token ao destino.
- [ ] Provocar falha de conexão durante a requisição de favoritos e repetir a operação: o aplicativo deve recuperar sem reinicialização.
- [ ] Conta vencida ou revogada volta ao login com orientação adequada.
- [ ] Falha transitória de rede não deve apagar a sessão sem resposta de
      revogação autenticada.
- [ ] Favoritos e recentes continuam vinculados ao usuário correto.
- [ ] O perfil apresenta somente usuário, plano e validade da própria conta.

## Critérios para lançamento
- [ ] Testar em pelo menos uma TV Box física e, se possível, mais de uma versão Android.
- [ ] Verificar foco D-pad, áudio, vídeo, buffer e encerramento em rede real.
- [ ] Hospedar API e PostgreSQL em ambiente seguro, com HTTPS e backups testados.
- [ ] Compilar versão release com o domínio HTTPS definitivo e assinatura Android
      de distribuição privada — não usar o APK debug como produto comercial.
- [ ] Distribuir somente conteúdos com os direitos de transmissão necessários.

**Status:** checklist de validação manual; marcar itens apenas após executar
fisicamente os testes. Compilação no GitHub não substitui teste em TV Box.
