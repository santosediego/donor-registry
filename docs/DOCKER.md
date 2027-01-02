# Como rodar com Docker

Um `docker compose` sobe três serviços: o banco (PostgreSQL 17), o backend e um proxy (nginx, com o front dentro), que é o único a publicar porta. As imagens são as mesmas em qualquer lugar; o que muda é o arquivo `.env`.

**Pré-requisito:** Docker com o plugin Compose (`docker compose version`). Nada de Java nem de Maven na máquina: as imagens compilam sozinhas (o front também, sem Node na máquina).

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

4. Pegue o **código de configuração**. O sistema responde em `http://<endereço>:<PROXY_PORT>` (a primeira tela pede esse código, depois cria o usuário e mostra o código de recuperação, e então aparece o login; a API, em `/api`, continua sendo uma alternativa, com o `curl` do ["Exemplo de uso"](EXECUTAR-LOCAL.md#exemplo-de-uso) ou a [coleção do Postman](postman/README.md)):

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

- **Proxmox:** o Docker dentro de um LXC precisa da opção `nesting` ligada (e, conforme a versão, `keyctl`) nas opções do contêiner. Testado num LXC não privilegiado com `nesting=1` e `keyctl=1`, as duas ligadas juntas (ver ["Ambientes testados"](#ambientes-testados)). Acesse só pela VPN; não abra a porta na internet.
- **VPS:** o HTTPS **não vem pronto**. O modelo `deploy/nginx/https.conf.example` (inativo) traz o passo a passo com certbot e a alternativa com Caddy. Com HTTPS use `COOKIE_SECURE=true`; com `true` e sem HTTPS o login "não pega" (o navegador descarta o cookie). **Não testado por mim:** a emissão do certificado com Let's Encrypt. Testei o mesmo arquivo com um certificado autoassinado.

## Ambientes testados

| Ambiente | Situação | Detalhes |
|---|---|---|
| Local (Docker em Linux) | testado | |
| LXC do Proxmox VE | testado em 24/12/2026 | Proxmox VE 9.3.1 (kernel 7.0.14-35-pve); LXC não privilegiado, Debian 13 (template 13.6), `nesting=1` e `keyctl=1`; Docker 29.10.2, Compose v5.8.1, buildx v0.39.1; 2 núcleos, 3 GB de RAM, 1 GB de swap, 16 GB de disco |
| VPS com HTTPS | **não testado** | |
| Windows | **não testado** | |

Números do teste no LXC, feito com o limite de memória do app em `320m` (o padrão da época):

- Primeiro `docker compose up -d --build`: build em 61 s; os três serviços `healthy` em 120 s, com os downloads (`db` em 5,9 s, `app` em 16,5 s).
- Memória no build: pico de 573 MB de processos (3048 MB contando o cache do kernel; 70 MB de swap).
- Em repouso: 459 MB usados e 70 MB de swap; `app` com 316 de 320 MiB, `db` com 44 MiB, `proxy` com 5,7 MiB.
- Disco: 3,5 GB usados de 16 (imagens 1,37 GB, volumes 48 MB, cache de build 1,65 GB).
- A partir de outra máquina da rede privada, `GET /setup/status` (teste feito antes do prefixo `/api`) respondeu `{"setupRequired":true,"canRestore":true}`.
- Backup e restauração funcionaram (1 doador restaurado, CSV exportado idêntico).
- Depois de reiniciar o LXC, o sistema voltou sozinho em cerca de 1 minuto, com os dados; a sessão caiu (401, esperado) e o login funcionou.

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
| `APP_MEM_LIMIT` | Limite de memória do app (padrão `768m`) | não |
| `TZ` | Fuso dos logs e da data do arquivo CSV exportado | não |
| `DB_DEV_PORT` | Porta no `127.0.0.1` para olhar o banco (só com `compose.dev.yaml`) | não |

### Memória do app (`APP_MEM_LIMIT`)

É o teto de memória do contêiner do app. A JVM usa 65% dele como heap, e é no heap que o Argon2id roda; o resto fica para metaspace, pilhas de threads e buffers nativos.

É um **teto, não uma reserva**: o Docker não separa essa memória de antemão, mas o servidor precisa ter a RAM livre quando o app crescer. Quando o servidor tem swap, o Docker deixa o app usar swap além do limite (o compose não define `memswap_limit`).

Medido **sem swap** (limite de swap igual ao de memória), com 2 CPUs de cota e 20 000 doadores:

- `320m` não sobe: sem nenhuma carga o app já usa cerca de 350 MiB.
- `512m` é morto pelo kernel em uma enxurrada de logins: nos 10 simultâneos antes do limite de hashes (Parte 18) e nos 30 com ele (Parte 19).
- `768m` passou em tudo (importação, 10, 30 e 60 logins, CSV, backup e restauração), com pico de 679,0 MiB.

O padrão é `768m` por decisão de projeto. A folga sobre o pico é de **13%**, abaixo dos 25% da regra definida antes de medir. Dez ou mais logins no mesmo instante não são o uso normal de uma equipe pequena. O LXC acima foi testado com `320m`, usando swap, e **não** com `768m`. Método, tabela e hipótese sobre o pico em [`PLANO.md`](PLANO.md#limite-de-hashes-de-senha-em-paralelo-parte-19).

**Limite de hashes de senha.** Cada verificação de senha (Argon2id) usa cerca de 19 MiB do heap, então rodam no máximo **2 ao mesmo tempo** (`app.password-hash.max-concurrent`); quem não consegue vaga em **3 s** (`app.password-hash.max-wait`) recebe `503` com `Retry-After`. O `compose.yaml` não repassa essas propriedades: no Docker valem os padrões.

## Portas

| Porta | Quem publica | Observação |
|---|---|---|
| `PROXY_PORT` (host) → 80 (proxy) | `proxy` | Única porta publicada em produção |
| 8080 (app) | ninguém | Só a rede interna; o proxy fala com ele |
| 5432 (banco) | ninguém | **Nunca** publicada no `compose.yaml` |
| `DB_DEV_PORT` (padrão 15432, só em `127.0.0.1`) → 5432 | `compose.dev.yaml` | Só para desenvolvimento: `docker compose -f compose.yaml -f compose.dev.yaml up -d` |

## Limite por endereço nas rotas de senha

O nginx do projeto limita, **por endereço do cliente**, `POST /api/auth/login`, `/api/auth/recovery`, `/api/auth/password`, `/api/setup/admin` e `/api/setup/code/verify`. As outras rotas não são limitadas.

| O quê | Valor | Onde alterar |
|---|---|---|
| Taxa | 30 por minuto (1 a cada 2 s) | `deploy/nginx/rate-limit.conf` |
| Rajada além da taxa | 10 (11 pedidos seguidos passam) | `deploy/nginx/locations.conf` |
| Pedidos simultâneos | 4 | `deploy/nginx/locations.conf` |

Acima disso o proxy responde **429** em JSON, com `Retry-After: 2`. Se mudar a taxa, mude também o `Retry-After`. Depois de editar: `docker compose restart proxy`. As cinco rotas dividem a mesma cota, e quem sai para o sistema pelo mesmo endereço (a mesma rede, atrás de NAT) também.

**Vale só com o nginx do projeto.** Com Caddy, Traefik ou o proxy de uma hospedagem na frente ou no lugar dele, o limite precisa ser refeito lá (um proxy na frente faz todos os clientes parecerem um só endereço para este nginx). As defesas do app (tentativas por endereço e limite de hashes) continuam valendo.

**Quem já tem um `https.conf`** copiado do modelo precisa acrescentar `include /etc/nginx/snippets/rate-limit.conf;` ao lado do `include` do `logging.conf`, e o volume do arquivo no `compose.vps.yaml`: sem o `include` o nginx não sobe (`zero size shared memory zone`).

**Também para quem já tem um `https.conf`:** o `locations.conf` agora inclui o `front-headers.conf`. Acrescente no `compose.vps.yaml` o volume `./deploy/nginx/front-headers.conf:/etc/nginx/snippets/front-headers.conf:ro`; sem ele o nginx não sobe (arquivo não encontrado).

## Hospedar o front em outro lugar não é suportado

Netlify, GitHub Pages e parecidos não funcionam com este sistema:

- **Cookies:** o da sessão e o do CSRF são `SameSite=Strict`: o navegador não os envia em pedidos vindos de outro site.
- **CSRF:** o front precisa ler o cookie `XSRF-TOKEN` para devolvê-lo no cabeçalho, e uma página não lê cookie de outro domínio.
- **CORS:** o app não tem nenhuma configuração de CORS, então o navegador barra a leitura das respostas por outra origem.
- **Proxy:** o prefixo `/api` e o limite por endereço nas rotas de senha moram no nginx do projeto.

## Recuperação e manutenção

- **Perdi a senha e o código de recuperação:** `docker compose run --rm app reset-admin` (pede a senha nova duas vezes, sem eco, e mostra um código de recuperação novo, uma vez). Veja ["Perdi a senha"](EXECUTAR-LOCAL.md#perdi-a-senha).
- **Backup e reinstalação:** com o administrador logado, exporte o backup criptografado (`POST /api/backup/export`). Para reinstalar: `docker compose down -v`, suba de novo e, ainda no primeiro uso, restaure o arquivo com o código de configuração e a senha do backup (`POST /api/setup/restore`; o proxy aceita até 17 MB nessa rota). Sem a senha do backup não há como recuperá-lo. Na tela, o primeiro acesso traz o cartão "Restaurar um backup". Para restaurar pela API, o corpo não é o arquivo puro (são 2 bytes com o tamanho da senha, a senha e o arquivo): monte-o com [`build-restore-body.py`](postman/build-restore-body.py), como explica o [`postman/README.md`](postman/README.md#restaurar-um-backup).
- **Testar a restauração sem tocar nos seus dados:** use um segundo projeto, com outra porta e outra sub-rede num `.env` só dele (`docker compose -p donor-registry-test --env-file <arquivo> up -d`). Exporte o backup pela [coleção do Postman](postman/README.md) na instalação de origem e restaure-o na nova pela tela. Apague o projeto de teste com `docker compose -p donor-registry-test down -v`. Use só dados fictícios.
- **Atualizar a versão:** `git pull` e `docker compose up -d --build`. Os dados ficam nos volumes `db-data` e `app-data`.
- **Quem já tem o stack no ar:** o proxy deixou de ser a imagem pronta do nginx e passa a ser construído, com o front dentro. Use `--build` (também depois de mudar o front); o contêiner do proxy é recriado. Os arquivos de `deploy/nginx/` continuam montados: mudou a configuração, basta `docker compose restart proxy`.
- **Os changeSets publicados estão congelados.** Desde a tag `v0.1.0`, um changeSet já aplicado não muda mais: toda mudança de esquema entra num changeSet novo, e atualizar de uma versão publicada para outra não exige recriar o banco. Um banco criado **antes** da `v0.1.0` ainda pode precisar ser recriado: se o app não subir sobre ele, leve os dados assim: (1) **antes** do `git pull`, com a versão antiga no ar, exporte o backup criptografado (`POST /backup/export`; a partir da versão que serve a API sob `/api`, `POST /api/backup/export`) e confira que o arquivo foi salvo; (2) `docker compose down -v` (**apaga os dados**); (3) `git pull` e `docker compose up -d --build`; (4) no primeiro uso, restaure o backup (`POST /api/setup/restore`, com o novo código de configuração; o corpo se monta com `docs/postman/build-restore-body.py`). Se a versão antiga já não sobe, volte o código ao commit anterior, exporte e siga os passos.
- **Limites do proxy:** 6 MB no geral, 17 MB só em `/api/setup/restore`; acima disso ele responde 413 em JSON. O banco e o app não aparecem na rede de fora. As rotas de senha têm também um limite por endereço (abaixo).
- **A API fica sob `/api`:** o proxy retira o prefixo antes de chamar o app (`/api/donors` chega como `/donors`). Qualquer caminho fora de `/api/` é do front e nunca chega ao app: um endereço antigo sem o prefixo devolve a página (`GET`) ou `405` (`POST` e afins). O cabeçalho `Location` sai com `/api` e com a porta do proxy; o campo `path` das respostas de erro sai **sem** `/api` (é o caminho que o app recebeu).

## Conferir os logs

`deploy/scripts/check-logs.sh` procura nos logs de `proxy`, `db` e `app` os textos que você informar, sem imprimi-los e sem alterar nada. Informe o projeto do compose e passe os valores pela variável, que não fica no histórico do shell:

```bash
read -rsp 'Valor a procurar: ' LOG_CHECK_VALUES; echo
export LOG_CHECK_VALUES
./deploy/scripts/check-logs.sh -p donor-registry
unset LOG_CHECK_VALUES
```

Saída `0`: nada encontrado. `1`: encontrado. `2`: não foi possível conferir (uso errado ou log vazio).
