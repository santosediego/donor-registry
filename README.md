# Registro de Doadores (Donor Registry)

[![CI](https://github.com/santosediego/donor-registry/actions/workflows/ci.yml/badge.svg?branch=dev)](https://github.com/santosediego/donor-registry/actions/workflows/ci.yml?query=branch%3Adev)

> A blood donor registry for donation days: register, search and look up donors through a REST API.
> Work in progress: there is no front end yet, and the `0.x` versions are unstable. The API already covers authentication, CSV export and import, report data and encrypted backup, and runs with Docker Compose.
> Built as an exercise in delegating development to an AI (Claude Code).

Sistema de registro de doadores de sangue para dias de coleta, com cadastro, busca e consulta de doadores, CSV, dados para o relatório e backup criptografado. Hoje é uma API, sem telas. Este projeto está **em desenvolvimento**; as versões publicadas ficam em [Releases](https://github.com/santosediego/donor-registry/releases).

## Status

O estado de cada parte está em [`docs/ROADMAP.md`](docs/ROADMAP.md).

**Já existe** (`backend/`, uma API REST em Spring Boot):

- Cadastro de doador, com endereço opcional (`POST /donors`), consulta por id (`GET /donors/{id}`), listagem paginada com busca por nome, CPF e RG (`GET /donors`), atualização completa (`PUT /donors/{id}`) e exclusão definitiva (`DELETE /donors/{id}`).
- **Exportação em CSV** de todos os doadores (`GET /donors/export`), pronta para o Excel brasileiro (`;`, acentos, CPF, telefone e CEP com máscara) e com proteção contra fórmulas. O arquivo tem dados pessoais e não é cifrado.
- **Importação de CSV** (`POST /donors/import`, parte `file`): lê o arquivo exportado, ou uma planilha equivalente em UTF-8 e separado por `;`, e cria só os doadores cujo CPF ainda não existe. É tudo ou nada, com os erros por linha; até 5 MB e 20 000 linhas.
- **Primeiro uso protegido:** o administrador é criado com um código de configuração (`/setup/...`), e o sistema devolve um código de recuperação, mostrado uma vez.
- **Login e logout** com sessão no servidor (em memória) e cookie, com limite de tentativas de login.
- **Rotas protegidas:** sem login, a API devolve 401; escritas (`POST`, `PUT`, `DELETE`) exigem o token CSRF.
- **Cabeçalhos de segurança** em toda resposta.
- **Limites da API:** corpo de até 64 KiB nas rotas que não são de envio de arquivo (acima, 413); texto com o caractere nulo é recusado (400); o token CSRF vai só no cabeçalho `X-XSRF-TOKEN`.
- **Dados da entidade:** nome, telefone e e-mail, lidos e gravados pelo administrador logado (`GET` e `PUT /settings`), e o **logo**, em PNG ou JPEG de até 1 MB (`PUT`, `GET` e `DELETE /settings/logo`).
- **Dados do relatório de doadores:** `GET /donors/ids?search=` devolve os ids de todos os resultados de uma busca (até 500, com a mesma regra de busca da listagem), e `POST /reports/donors` recebe uma lista de até 500 ids e devolve a entidade (nome, telefone, e-mail, se tem logo), a data de emissão e os doadores com todos os campos e o endereço, por nome, numa única consulta. Id repetido é unido e id que não existe mais vai em `notFound`. Quem vai montar e imprimir a página é o front, que ainda não existe; nada é gravado.
- **Alterar a senha** logado (`POST /auth/password`), **redefinir a senha pelo código de recuperação** (`POST /auth/recovery`) e o **comando de redefinição do administrador** no terminal do servidor (ver "Perdi a senha").
- **Backup criptografado:** o administrador logado gera um arquivo cifrado com uma senha própria do backup (`POST /backup/export`; AES-256-GCM, chave derivada por Argon2id) e uma instalação nova o restaura no primeiro uso (`POST /setup/restore`, só sem administrador e sem doadores, com o código de primeiro uso). Tudo ou nada; sem a senha o arquivo não se recupera. `GET /setup/status` informa `canRestore`.
- **UF do endereço** restrita às 27 siglas.
- **Docker:** um `docker compose` sobe banco, API e proxy (nginx). Ver "Como rodar com Docker".
- **Logs sem dados pessoais** nos três serviços, com os limites descritos em "Segurança e limites".
- **Coleção do Postman** com todas as rotas, em [`docs/postman/`](docs/postman/README.md).
- Integração contínua (CI) no GitHub Actions e suíte de testes automatizados.

**Ainda não existe** (ver o ROADMAP): front-end (e a tela do relatório e a do backup) e 2FA.

> [!WARNING]
> A API está na `0.x`, que é instável. Não a exponha na internet sem um proxy com HTTPS na frente (ver "Cookie de sessão e proxy").

## Dados fictícios

> [!WARNING]
> Todos os dados de exemplo, de teste e de documentação deste repositório são **fictícios**.

## Stack

| Item | Tecnologia |
|------|------------|
| Java | 25 (LTS) |
| Spring Boot | 4.1.2 |
| Maven | via Maven Wrapper (`./mvnw`) |
| Persistência | Spring Data JPA (Hibernate) |
| Migrações de banco | Liquibase (YAML) |
| Banco em desenvolvimento | PostgreSQL 17 |
| Banco nos testes e na demonstração | H2 em memória |
| Distribuição | Docker Compose, com nginx como proxy |

## Como rodar localmente

**Pré-requisito:** JDK 25. O Maven não precisa estar instalado, pois o projeto usa o Maven Wrapper. Sem Java na máquina, use o caminho de ["Como rodar com Docker"](#como-rodar-com-docker).

### Perfis do Spring

A variável de ambiente `APP_PROFILE` escolhe o perfil. Se ela não for definida, vale `dev`.

| Perfil | Banco | Dados de exemplo |
|--------|-------|------------------|
| `dev` (padrão) | PostgreSQL | Sim |
| `test` | H2 em memória | Sim |
| `prod` | PostgreSQL | Não |

### Modo demonstração (caminho mais curto)

Usa o perfil `test` (H2 em memória): não precisa de PostgreSQL nem de configuração. Os dados somem quando a aplicação para. O banco já vem com doadores de exemplo.

```bash
cd backend
APP_PROFILE=test ./mvnw spring-boot:run
```

A API sobe em `http://localhost:8080`.

**O perfil `test` é para demonstração local, não para hospedar.**

### Modo desenvolvimento (PostgreSQL)

Usa o perfil `dev`. A aplicação exige:

- PostgreSQL 17;
- um banco já criado;
- um usuário com permissão para criar tabelas.

O Liquibase cria as tabelas e carrega os dados de exemplo na primeira execução.

1. Copie o modelo de variáveis e preencha com os dados do seu banco. O arquivo `.env` está no `.gitignore`; nunca o versione.

   ```bash
   cd backend
   cp .env.example .env
   ```

   | Variável | Para que serve |
   |----------|----------------|
   | `DB_URL` | URL JDBC, por exemplo `jdbc:postgresql://localhost:5432/donor_registry_dev` |
   | `DB_USERNAME` | Usuário do banco |
   | `DB_PASSWORD` | Senha do banco |

   Nenhuma das três variáveis tem valor padrão: se faltar alguma, a aplicação não sobe. As mesmas variáveis também podem ser definidas no ambiente, em vez do `.env`.

   Variáveis opcionais (valem em qualquer perfil):

   | Variável | Para que serve |
   |----------|----------------|
   | `APP_PROFILE` | Perfil do Spring: `dev` (padrão), `test` ou `prod` |
   | `SETUP_CODE` | Código de configuração escolhido por você, 8 caracteres no formato `XXXX-XXXX` (sem 0, O, 1, I, L). Sem ele, o sistema gera um. Inválido: a aplicação não sobe |
   | `APP_DATA_DIR` | Pasta de dados, onde fica o `setup-code.txt` (padrão: `data`, relativa a de onde a aplicação roda) |
   | `APP_TRUSTED_PROXIES` | Endereços IP do proxy reverso, separados por vírgula. Só deles o sistema aceita o `X-Forwarded-For`, usado no limite de tentativas. Sem proxy, deixe vazia |

2. Inicie a API:

   ```bash
   ./mvnw spring-boot:run
   ```

### Cookie de sessão e proxy

- **O cookie de sessão é `Secure` por padrão**, ou seja, só viaja por HTTPS. Os perfis `dev` e `test` o liberam para HTTP em `localhost`; o perfil `prod` **não**: rodar `prod` em `http://localhost` não mantém o login (o navegador e o `curl` descartam o cookie). Em produção, use HTTPS.
- **Front e API ficarão na mesma origem.** Ainda não há front: hoje a API responde na raiz, inclusive atrás do proxy do Docker. Quando ele existir, o proxy servirá o front em `/` e a API em `/api`, tirando o `/api` antes de repassar (a API não tem prefixo). Subdomínios ou domínios separados não são suportados (não há CORS).
- Atrás de um proxy, defina `APP_TRUSTED_PROXIES`; sem ela, todos parecem vir do mesmo endereço e qualquer pessoa consegue bloquear o login do administrador.

### Exemplo de uso

O fluxo completo, em modo demonstração (`APP_PROFILE=test ./mvnw spring-boot:run`, API em `http://localhost:8080`). Todos os comandos abaixo foram executados contra essa API.

**1. Primeiro uso.** Sem administrador, a API gera um **código de configuração** e o mostra num quadro no log de inicialização (e no arquivo `data/setup-code.txt`, dentro da pasta de onde a aplicação roda). Leia-o de lá. Depois crie o administrador (a senha precisa de pelo menos 15 caracteres):

```bash
curl -s http://localhost:8080/setup/status        # {"setupRequired":true,"canRestore":false}

curl -s -X POST http://localhost:8080/setup/admin \
  -H 'Content-Type: application/json' \
  -d '{"setupCode":"XXXX-XXXX","username":"admin","password":"uma senha longa de exemplo"}'
```

No modo demonstração há doadores de exemplo, então `canRestore` é `false`; numa instalação Docker zerada é `true`.

A resposta é `201` com `{"id":1,"recoveryCode":"XXXX-XXXX-XXXX-XXXX"}`. **Anote o código de recuperação agora: ele aparece só esta vez** e serve para redefinir a senha se você a perder. Depois disso o primeiro uso se fecha.

**2. Login**, guardando o cookie de sessão no arquivo `cookies.txt` (resposta `204`):

```bash
curl -s -o /dev/null -w '%{http_code}\n' -c cookies.txt -b cookies.txt -X POST http://localhost:8080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"uma senha longa de exemplo"}'
```

**3. Um `GET` qualquer**, para a API entregar o cookie `XSRF-TOKEN`. Sem login, a API responde `401`:

```bash
curl -s -c cookies.txt -b cookies.txt 'http://localhost:8080/donors?search=ada'
```

**4. Criar um doador.** `POST`, `PUT` e `DELETE` exigem o cabeçalho `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN` (sem ele, `403`). O CPF precisa ter dígitos verificadores válidos; o do exemplo é um CPF de teste válido.

```bash
TOKEN=$(awk '$6=="XSRF-TOKEN"{print $7}' cookies.txt)

curl -i -c cookies.txt -b cookies.txt -X POST http://localhost:8080/donors \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $TOKEN" \
  -d '{
    "name": "Ada Exemplo",
    "cpf": "52998224725",
    "birthDate": "1990-05-20",
    "gender": "F",
    "phone": "11999990000",
    "bloodType": "O+"
  }'
```

A resposta é `201 Created`, com o doador no corpo e a URL do novo registro no cabeçalho `Location`. Para buscar de novo (passo 3) e para sair:

```bash
curl -s -o /dev/null -w '%{http_code}\n' -c cookies.txt -b cookies.txt -X POST http://localhost:8080/auth/logout   # 204
```

Os campos e as regras de validação estão na seção 7 do [`docs/PLANO.md`](docs/PLANO.md).

### Perdi a senha

Há três caminhos, do mais simples ao mais drástico:

1. **Lembro a senha:** logado, `POST /auth/password` com `{"currentPassword":"...","newPassword":"..."}` (rota protegida, exige o token CSRF como no passo 4). As outras sessões abertas são encerradas.
2. **Esqueci a senha, tenho o código de recuperação:** `POST /auth/recovery` com `{"recoveryCode":"XXXX-XXXX-XXXX-XXXX","newPassword":"..."}` (rota pública, sem login). A resposta traz um **código novo, mostrado uma vez**; o usado deixa de valer.
3. **Perdi a senha e o código:** o **comando de redefinição do administrador**, rodado no terminal por quem administra o servidor. Ele **nunca existe como endpoint nem como botão**.

O comando de redefinição pede a nova senha **no terminal, sem eco e duas vezes** (ela **nunca** vai como argumento), troca a senha, gera um **código de recuperação novo e o mostra uma vez, só no terminal** (não passa pelo log) e **não apaga doador nem configuração**. Recusa se não houver administrador e se o terminal não for interativo.

```bash
cd backend
./mvnw clean package -DskipTests
java -jar target/donor-registry-*.jar reset-admin
```

Rode com as **mesmas variáveis de ambiente do servidor** (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_PROFILE`...), para falar com o mesmo banco (no modo demonstração, o H2 em memória é só do processo do servidor: o comando não o enxerga; use o PostgreSQL). O servidor **não precisa estar parado**: as sessões abertas morrem no pedido seguinte. Dois avisos:

- Um bloqueio do limite de tentativas de login que já estivesse ativo no servidor continua (até 15 minutos), porque o comando não alcança a memória dele. Reiniciar o servidor também o zera.
- Pensado para um operador e um administrador: se duas pessoas rodarem o comando ao mesmo tempo, vale a última gravação.

**Com Docker:** `docker compose run --rm app reset-admin` (contêiner próprio só para o comando; testado). Use `run`, **não** `exec`: o `exec` abriria uma segunda JVM dentro do contêiner do servidor, com a memória dividida. O comando precisa de terminal (`run` já abre um quando você está num); sem terminal ele recusa. Ele não sobe o servidor, não ocupa porta e não mexe no código de primeiro uso. Detalhes em "Como rodar com Docker".

## Como rodar com Docker

Um `docker compose` sobe três serviços: o banco (PostgreSQL 17), o backend e um proxy (nginx), que é o único a publicar porta. A imagem é a mesma em qualquer lugar; o que muda é o arquivo `.env`.

**Pré-requisito:** Docker com o plugin Compose (`docker compose version`). Nada de Java nem de Maven na máquina: a imagem compila sozinha.

### Passo a passo (qualquer ambiente)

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

4. Pegue o **código de configuração**. A API responde em `http://<endereço>:<PROXY_PORT>` (ainda não há telas: faça o primeiro uso com o `curl` do "Exemplo de uso" ou com a [coleção do Postman](docs/postman/README.md)):

   ```bash
   docker compose logs app | grep "Código de configuração"
   docker compose exec app cat /app/data/setup-code.txt     # se o log já rodou
   ```

5. Para parar: `docker compose down` (os dados ficam). **`docker compose down -v` apaga os volumes**, ou seja, o banco e o código de configuração: o sistema volta ao primeiro uso.

### Por ambiente

| | Local | LXC do Proxmox (por VPN) | VPS pública |
|---|---|---|---|
| Modelo | `deploy/env/local.env.example` | `deploy/env/proxmox.env.example` | `deploy/env/vps.env.example` |
| `COOKIE_SECURE` | `false` (HTTP) | `false` (HTTP no endereço interno) | `true` (HTTPS) |
| `PROXY_BIND` | `127.0.0.1` (só a sua máquina) | `0.0.0.0` (a VPN alcança) | `0.0.0.0` |
| `PROXY_PORT` | `8080` (ou outra livre) | `80` | `80` e `443` (veja HTTPS) |
| `TZ` | `America/Sao_Paulo` | `UTC` | `UTC` |

- **Proxmox:** o Docker dentro de um LXC precisa da opção `nesting` ligada (e, conforme a versão, `keyctl`) nas opções do contêiner. Acesse só pela VPN; não abra a porta na internet. **Não testado por mim.**
- **VPS:** o HTTPS **não vem pronto**. O modelo `deploy/nginx/https.conf.example` (inativo) traz o passo a passo com certbot e a alternativa com Caddy. Com HTTPS use `COOKIE_SECURE=true`; com `true` e sem HTTPS o login "não pega" (o navegador descarta o cookie). **Não testado por mim:** a emissão do certificado com Let's Encrypt. Testei o mesmo arquivo com um certificado autoassinado.

### Variáveis do `.env`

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

### Portas

| Porta | Quem publica | Observação |
|---|---|---|
| `PROXY_PORT` (host) → 80 (proxy) | `proxy` | Única porta publicada em produção |
| 8080 (app) | ninguém | Só a rede interna; o proxy fala com ele |
| 5432 (banco) | ninguém | **Nunca** publicada no `compose.yaml` |
| `DB_DEV_PORT` (padrão 15432, só em `127.0.0.1`) → 5432 | `compose.dev.yaml` | Só para desenvolvimento: `docker compose -f compose.yaml -f compose.dev.yaml up -d` |

### Recuperação e manutenção

- **Perdi a senha e o código de recuperação:** `docker compose run --rm app reset-admin` (pede a senha nova duas vezes, sem eco, e mostra um código de recuperação novo, uma vez). Veja "Perdi a senha".
- **Backup e reinstalação:** com o administrador logado, exporte o backup criptografado (`POST /backup/export`). Para reinstalar: `docker compose down -v`, suba de novo e, ainda no primeiro uso, restaure o arquivo com o código de configuração e a senha do backup (`POST /setup/restore`; o proxy aceita até 17 MB nessa rota). Sem a senha do backup não há como recuperá-lo.
- **Atualizar a versão:** `git pull` e `docker compose up -d --build`. Os dados ficam nos volumes `db-data` e `app-data`.
- **Até a versão `v0.1.0`, mudar changeSets exige recriar o banco.** Se a atualização mexeu em `backend/src/main/resources/db/changelog/`, o app não sobe sobre o banco antigo. Para levar os dados: (1) **antes** do `git pull`, com a versão antiga no ar, exporte o backup criptografado (`POST /backup/export`) e confira que o arquivo foi salvo; (2) `docker compose down -v` (**apaga os dados**); (3) `git pull` e `docker compose up -d --build`; (4) no primeiro uso, restaure o backup (`POST /setup/restore`, com o novo código de configuração; o corpo se monta com `docs/postman/build-restore-body.py`). Se a versão antiga já não sobe, volte o código ao commit anterior, exporte e siga os passos. A partir da tag `v0.1.0`, um changeSet já aplicado não muda mais: toda mudança de esquema entra num changeSet novo, e atualizar de uma versão publicada para outra não exige recriar o banco. Um banco criado **antes** da `v0.1.0` ainda pode precisar dos passos acima.
- **Limites do proxy:** 6 MB no geral, 17 MB só em `/setup/restore`; acima disso ele responde 413 em JSON. O banco e o app não aparecem na rede de fora.

### Conferir os logs

`deploy/scripts/check-logs.sh` procura nos logs de `proxy`, `db` e `app` os textos que você informar, sem imprimi-los e sem alterar nada. Informe o projeto do compose e passe os valores pela variável, que não fica no histórico do shell:

```bash
read -rsp 'Valor a procurar: ' LOG_CHECK_VALUES; echo
export LOG_CHECK_VALUES
./deploy/scripts/check-logs.sh -p donor-registry
unset LOG_CHECK_VALUES
```

Saída `0`: nada encontrado. `1`: encontrado. `2`: não foi possível conferir (uso errado ou log vazio).

## Segurança e limites

O sistema protege o acesso pela aplicação (login, sessão, CSRF). Ele **não cifra os dados no banco**: quem tiver acesso ao servidor ou ao banco tem acesso a tudo, inclusive ao comando de redefinição do administrador. Por isso: não exponha o PostgreSQL na rede (deixe-o acessível só ao sistema; o `compose.yaml` já não o publica); proteja o `.env` (permissão restrita, por exemplo `chmod 600 .env`) e use disco cifrado no servidor; guarde os backups em local seguro (o arquivo é cifrado, mas a senha dele não é recuperável); use HTTPS na frente do sistema. Os dados dos doadores são pessoais: quem instala e opera o sistema é responsável por protegê-los. O projeto é distribuído sob a licença MIT, sem garantias.

**O que os logs registram.** Os três logs que o `docker compose logs` mostra (`proxy`, `db` e `app`) **não** registram CPF, RG, nome, telefone, senha, código de recuperação, texto digitado numa busca nem nome de arquivo enviado: só método, caminho (sem a parte depois do `?`), status, tamanho, tempo, contagens e ids. Registram o **endereço IP** de quem acessa e, na primeira subida, o **código de primeiro uso** (uso único; o log fica no disco do Docker até a rotação). Ficam três limites: o `error_log` do nginx cita a requisição inteira, com a query, quando o próprio proxy erra (app fora do ar, corpo grande demais); algumas mensagens de erro do PostgreSQL citam um valor; e o endereço da busca (`?search=`) **é dado pessoal fora do log**, por exemplo no histórico do navegador do administrador. Detalhes em `docs/PLANO.md`, seção "Logs sem dados pessoais (Parte 15)".

## Como rodar os testes

```bash
cd backend
./mvnw test
```

Todos os testes devem passar. Eles usam o perfil `test` (H2 em memória), então não precisam de PostgreSQL.

## Como lançar uma versão

O [release-please](https://github.com/googleapis/release-please) lê os commits que chegam à `main` e abre um **PR de release**, com a versão nova no `backend/pom.xml` e o `CHANGELOG.md`. Quando você faz o merge desse PR, ele cria a tag `vX.Y.Z` e o GitHub Release. Ninguém muda a versão, cria tag nem edita o `CHANGELOG.md` à mão. A branch-alvo (`main`) é explícita no workflow (`target-branch`), porque o padrão da action é a branch padrão do repositório, que aqui é a `dev`.

O tipo do commit decide a versão: `fix:` sobe o último número (`0.1.0` → `0.1.1`); `feat:` sobe o do meio (`0.1.0` → `0.2.0`); enquanto for `0.x`, uma mudança incompatível (`feat!:`) também sobe o do meio; `docs`, `test`, `refactor`, `chore`, `build` e `ci` não geram versão. A `1.0.0` só sai a pedido: um commit com o rodapé `Release-As: 1.0.0`.

### Uma vez só: ajustar o repositório

Faça **antes** do primeiro PR `dev` → `main`.

1. No repositório, abra **Settings** → **Actions** → **General**. No fim da página, em **Workflow permissions**, marque **Allow GitHub Actions to create and approve pull requests** e clique em **Save**.
2. Abra **Settings** → **General** e desça até **Pull Requests**. Deixe marcado **Allow merge commits** e desmarque **Allow squash merging** e **Allow rebase merging**.

Não há segredo (*secret*) nem token para criar.

### O hábito em todo merge

Ao clicar em **Merge pull request**, o GitHub mostra duas caixas. **Apague o texto da caixa de baixo** (a descrição do merge commit) e só então clique em **Confirm merge**. O GitHub preenche essa caixa com o título do PR, e o release-please leria esse título como mais um commit: a mudança apareceria duas vezes no changelog. Na `0.1.0` essas duplicatas vão aparecer, porque os merges antigos já têm o texto.

### A cada versão

1. **Leve a `dev` para a `main`.** Em **Pull requests** → **New pull request**, escolha **base: `main`** e **compare: `dev`**. Use um título com `chore:` (por exemplo `chore: release dev to main`). Espere o CI ficar verde e faça o merge (apagando a descrição).
2. **Ache o PR de release.** Em um ou dois minutos aparece em **Pull requests** um PR chamado `chore(main): release X.Y.Z`. Se não aparecer, abra **Actions** → **Release Please** e veja o erro; depois de corrigir, use **Re-run all jobs**. Sem nenhum commit `feat` ou `fix` novo, ele não é aberto.
3. **Libere o CI.** No PR de release, perto do botão de merge, clique em **Approve workflows to run**. O GitHub pede isso porque o PR foi aberto por um robô. Se o botão não aparecer e o `build-and-test` ficar esperando, feche o PR e reabra (**Close pull request** → **Reopen pull request**).
4. **Confira antes do merge**, na aba **Files changed**: a versão em `backend/pom.xml` e em `.release-please-manifest.json` é a esperada (no primeiro, o GitHub também vai mostrar as duas primeiras linhas do `<project>` juntadas numa só, e isso é só formatação); o `CHANGELOG.md` lista o que você espera e não tem dado pessoal; nenhum outro arquivo mudou; `build-and-test` e `docker-image` estão verdes. Não faça commits nesse PR nem mexa nas etiquetas dele. Se entrar coisa nova na `main`, ele se atualiza sozinho e pede a liberação do CI de novo.
5. **Faça o merge do PR de release** (apagando a descrição).
6. **Confira o resultado.** Em **Actions**, a execução **Release Please** ficou verde; na página inicial, **Releases** mostra `vX.Y.Z` com a tag; no seu computador, `git switch main && git pull && docker compose up -d --build` sobe os três serviços (`docker compose ps` mostra `healthy` no app). Antes da `v0.1.0`, veja o aviso sobre changeSets em "Recuperação e manutenção".
7. **Traga a release de volta para a `dev`** (o commit da versão só existe na `main`). Em **Pull requests** → **New pull request**, escolha **base: `dev`** e **compare: `main`**, título `chore: sync main into dev`, espere o CI e faça o merge (apagando a descrição). Não apague a branch `main`. Depois, `git switch dev && git pull`.

**A exceção ao fluxo de branches:** a `main` só recebe PR vindo da `dev`, menos o PR de release, que vem da branch do robô (`release-please--branches--main...`) direto para a `main`.

## Documentação

- [`docs/PLANO.md`](docs/PLANO.md): visão geral, decisões de projeto, modelagem, regras da API e backlog.
- [`docs/ROADMAP.md`](docs/ROADMAP.md): as partes do projeto e o estado de cada uma.
- [`docs/postman/`](docs/postman/README.md): a coleção do Postman da API e como usá-la.
- [`docs/design/`](docs/design/): protótipos de tela em HTML, referência visual para o futuro front-end (não são código de produção).

## Como este projeto foi feito

Este projeto é um exercício de **desenvolvimento delegado a uma IA**. O código foi gerado pelo Claude Code; eu escrevi os cenários de teste, revisei cada PR e fiz todos os merges. O trabalho é dividido em partes: uma branch por parte, um PR para cada, e testes com verificações propositais ("quebrar o código" para provar que o teste falha) em cada etapa.

## Licença

[MIT](LICENSE)
