# Backup e restauração local do PostgreSQL

Esses comandos valem **apenas** para o ambiente local `compose.staging.yml`, e devem ser executados na raiz do projeto.

## Criar backup
No Linux/macOS, execute `bash scripts/backup-staging.sh`. O arquivo é gravado na pasta `backups/` com permissões restritas. A pasta está no `.gitignore`. O backup pode conter dados pessoais e financeiros: guarde uma cópia criptografada fora do computador, com acesso restrito.

No Windows, pelo Docker Desktop/PowerShell, use `docker compose -f compose.staging.yml exec -T postgres pg_dump -U nexus -d nexus_play -Fc -f /tmp/nexus.dump` e depois `docker compose -f compose.staging.yml cp postgres:/tmp/nexus.dump ./nexus.dump`. Guarde e proteja o arquivo.

## Restauração — requer parada planejada
**Atenção: a restauração pode substituir informações do banco. Nunca execute no ambiente real sem cópia verificada e confirmação de todos os envolvidos.** Teste primeiro em uma instância PostgreSQL isolada, com banco vazio.

Num ambiente de testes isolado, confirme a integridade básica com:

```bash
docker compose -f compose.staging.yml cp ./backups/SEU_ARQUIVO.dump postgres:/tmp/restore.dump
docker compose -f compose.staging.yml exec -T postgres pg_restore -l /tmp/restore.dump
```

Esses comandos apenas listam o conteúdo; **não restauram nem sobrescrevem dados**. Planeje uma restauração completa em um banco separado para validar consistência.

## Antes de produção
Defina retenção, backups automáticos periódicos, armazenamento externo cifrado, alerta de falha e teste regular de recuperação. O script local não substitui essa política.
