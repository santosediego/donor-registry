# Como rodar com Docker

Um `docker compose` sobe três serviços: o banco (PostgreSQL 17), o backend e um proxy (nginx), que é o único a publicar porta. A imagem é a mesma em qualquer lugar; o que muda é o arquivo `.env`.

**Pré-requisito:** Docker com o plugin Compose (`docker compose version`). Nada de Java nem de Maven na máquina: a imagem compila sozinha.

## Passo a passo (qualquer ambiente)

1. Copie o modelo do seu ambiente para a raiz do repositório como `.env` (o `.env` fica fora do Git):

   ```bash
   cp deploy/env/local.env.example .env      # ou proxmox.env.example, ou vps.env.example
   ```

2. Preencha o `.env`. O essencial é a senha do banco; gere uma assim:

   ```bash
   openssl rand -base64 24
   ```

   Sem `DB_USERNAME`, `DB_PASSWORD` e `COOKIE_SECURE` o compose nem sobe (a mensagem diz qual falta).

3. Suba (a primeira vez constrói a imagem, cerca de 1 minuto num notebook comum):

   ```bash
   docker compose up -d --build
   docker compose ps          # db, app e proxy "healthy"
   ```

4. Pegue o **código de configuração**. A API responde em `http://<endereço>:<PROXY_PORT>` (ainda não há telas: faça o primeiro uso com o `curl` do ["Exemplo de uso"](EXECUTAR-LOCAL.md#exemplo-de-uso) ou com a [coleção do Postman](postman/README.md)):

   ```bash
   docker compose logs app | grep "Código de configuração"
   docker compose exec app cat /app/data/setup-code.txt     # se o log já rodou
   ```

5. Para parar: `docker compose down` (os dados ficam). **`docker compose down -v` apaga os volumes**, ou seja, o banco e o código de configuração: o sistema volta ao primeiro uso.

## Por ambiente

| | Local | LXC do Proxmox (por VPN) | VPS pública |
|---|---|---|---|
| Modelo | `deploy/env/local.env.example` | `deploy/env/proxmox.env.example` | `deploy/env/vps.env.example` |
| `COOKIE_SECURE` | `false` (HTTP) | `false` (HTTP no endereço interno) | `true` (HTTPS) |
| `PROXY_BIND` | `127.0.0.1` (só a sua máquina) | `0.0.0.0` (a VPN alcança) | `0.0.0.0` |
| `PROXY_PORT` | `8080` (ou outra livre) | `80` | `80` e `443` (veja HTTPS) |
| `TZ` | `America/Sao_Paulo` | `UTC` | `UTC` |

- **Proxmox:** o Docker dentro de um LXC precisa da opção `nesting` ligada (e, conforme a versão, `keyctl`) nas opções do contêiner. Acesse só pela VPN; não abra a porta na internet. **Não testado por mim.**
- **VPS:** o HTTPS **não vem pronto**. O modelo `deploy/nginx/https.conf.example` (inativo) traz o passo a passo com certbot e a alternativa com Caddy. Com HTTPS use `COOKIE_SECURE=true`; com `true` e sem HTTPS o login "não pega" (o navegador descarta o cookie). **Não testado por mim:** a emissão do certificado com Let's Encrypt. Testei o mesmo arquivo com um certificado autoassinado.

## Variáveis do `.env`

| Variável | Para que serve | Segredo? |
|---|---|---|
| `DB_NAME` | Nome do banco (padrão `donor_registry`) | não |
| `DB_USERNAME` | Usuário do banco | não |
| `DB_PASSWORD` | Senha do banco. Obrigatória, sem valor padrão | **sim** |
| `SETUP_CODE` | Código de configuração fixo (`XXXX-XXXX`); vazio = o sistema gera | **sim**, se definido |
| `COOKIE_SECURE` | `true` com HTTPS, `false` em HTTP | não |
| `PROXY_BIND` | Endereço em que o proxy escuta no host | não |
| `PROXY_PORT` | Porta publicada pelo proxy | não |
| `NETWORK_SUBNET` | Sub-rede interna (não pode colidir com a LAN ou a VPN) | não |
| `PROXY_IP` | IP fixo do proxy, dentro da sub-rede. É o único de que o app aceita o `X-Forwarded-For` | não |
| `APP_MEM_LIMIT` | Limite de memória do app (padrão `320m`) | não |
| `TZ` | Fuso dos logs e da data do arquivo CSV exportado | não |
| `DB_DEV_PORT` | Porta no `127.0.0.1` para olhar o banco (só com `compose.dev.yaml`) | não |

## Portas

| Porta | Quem publica | Observação |
|---|---|---|
| `PROXY_PORT` (host) → 80 (proxy) | `proxy` | Única porta publicada em produção |
| 8080 (app) | ninguém | Só a rede interna; o proxy fala com ele |
| 5432 (banco) | ninguém | **Nunca** publicada no `compose.yaml` |
| `DB_DEV_PORT` (padrão 15432, só em `127.0.0.1`) → 5432 | `compose.dev.yaml` | Só para desenvolvimento: `docker compose -f compose.yaml -f compose.dev.yaml up -d` |

## Recuperação e manutenção

- **Perdi a senha e o código de recuperação:** `docker compose run --rm app reset-admin` (pede a senha nova duas vezes, sem eco, e mostra um código de recuperação novo, uma vez). Veja ["Perdi a senha"](EXECUTAR-LOCAL.md#perdi-a-senha).
- **Backup e reinstalação:** com o administrador logado, exporte o backup criptografado (`POST /backup/export`). Para reinstalar: `docker compose down -v`, suba de novo e, ainda no primeiro uso, restaure o arquivo com o código de configuração e a senha do backup (`POST /setup/restore`; o proxy aceita até 17 MB nessa rota). Sem a senha do backup não há como recuperá-lo.
- **Atualizar a versão:** `git pull` e `docker compose up -d --build`. Os dados ficam nos volumes `db-data` e `app-data`.
- **Até a versão `v0.1.0`, mudar changeSets exige recriar o banco.** Se a atualização mexeu em `backend/src/main/resources/db/changelog/`, o app não sobe sobre o banco antigo. Para levar os dados: (1) **antes** do `git pull`, com a versão antiga no ar, exporte o backup criptografado (`POST /backup/export`) e confira que o arquivo foi salvo; (2) `docker compose down -v` (**apaga os dados**); (3) `git pull` e `docker compose up -d --build`; (4) no primeiro uso, restaure o backup (`POST /setup/restore`, com o novo código de configuração; o corpo se monta com `docs/postman/build-restore-body.py`). Se a versão antiga já não sobe, volte o código ao commit anterior, exporte e siga os passos. A partir da tag `v0.1.0`, um changeSet já aplicado não muda mais: toda mudança de esquema entra num changeSet novo, e atualizar de uma versão publicada para outra não exige recriar o banco. Um banco criado **antes** da `v0.1.0` ainda pode precisar dos passos acima.
- **Limites do proxy:** 6 MB no geral, 17 MB só em `/setup/restore`; acima disso ele responde 413 em JSON. O banco e o app não aparecem na rede de fora.

## Conferir os logs

`deploy/scripts/check-logs.sh` procura nos logs de `proxy`, `db` e `app` os textos que você informar, sem imprimi-los e sem alterar nada. Informe o projeto do compose e passe os valores pela variável, que não fica no histórico do shell:

```bash
read -rsp 'Valor a procurar: ' LOG_CHECK_VALUES; echo
export LOG_CHECK_VALUES
./deploy/scripts/check-logs.sh -p donor-registry
unset LOG_CHECK_VALUES
```

Saída `0`: nada encontrado. `1`: encontrado. `2`: não foi possível conferir (uso errado ou log vazio).
