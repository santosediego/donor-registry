# Como rodar localmente

Como subir a API na sua máquina, com o Maven Wrapper, e rodar os testes.

## Pré-requisitos e stack

| Item | Tecnologia |
|------|------------|
| Java | 25 (LTS) |
| Spring Boot | 4.2.1 |
| Maven | via Maven Wrapper (`./mvnw`) |
| Persistência | Spring Data JPA (Hibernate) |
| Migrações de banco | Liquibase (YAML) |
| Banco em desenvolvimento | PostgreSQL 17 |
| Banco nos testes e na demonstração | H2 em memória |
| Distribuição | Docker Compose, com nginx como proxy |

**Pré-requisito:** JDK 25. O Maven não precisa estar instalado, pois o projeto usa o Maven Wrapper. Sem Java na máquina, use o caminho de ["Como rodar com Docker"](DOCKER.md).

## Perfis do Spring

A variável de ambiente `APP_PROFILE` escolhe o perfil. Se ela não for definida, vale `dev`.

| Perfil | Banco | Dados de exemplo |
|--------|-------|------------------|
| `dev` (padrão) | PostgreSQL | Sim |
| `test` | H2 em memória | Sim |
| `prod` | PostgreSQL | Não |

## Modo demonstração (caminho mais curto)

Usa o perfil `test` (H2 em memória): não precisa de PostgreSQL nem de configuração. Os dados somem quando a aplicação para. O banco já vem com doadores de exemplo.

```bash
cd backend
APP_PROFILE=test ./mvnw spring-boot:run
```

A API sobe em `http://localhost:8080`.

**O perfil `test` é para demonstração local, não para hospedar.**

## Modo desenvolvimento (PostgreSQL)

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

## Front em desenvolvimento

Precisa do Node 24.15 ou mais novo (o `frontend/.nvmrc` traz a versão usada na imagem e no CI) e do npm 11.10 ou mais novo.

Num terminal, suba o app (por exemplo no modo demonstração, acima). Em outro:

```bash
cd frontend
npm ci
npm run dev
```

A página abre em `http://localhost:5173`. O servidor de desenvolvimento repassa `/api/...` para `http://localhost:8080`, tirando o prefixo, como o nginx faz. Se o app estiver em outro endereço, crie `frontend/.env.local` (fora do Git) com `API_PROXY_TARGET=http://localhost:9090`.

**Ver a tela do código de configuração.** Com o app sem administrador, `http://localhost:5173` leva a `/setup`. O código aparece no quadro do log, no terminal do `./mvnw` (e também em `backend/data/setup-code.txt`). Depois que o administrador existe, a tela não aparece mais: a página leva ao login.

**Ver a lista de doadores.** Entre com o usuário criado. A lista precisa de doadores: os modos demonstração e desenvolvimento já trazem doadores de exemplo (fictícios). Numa instalação vazia (Docker), crie-os pela API, como no ["Exemplo de uso"](#exemplo-de-uso), ou importe um CSV pela [coleção do Postman](postman/README.md). Use só dados fictícios.

**Testar a restauração** (só com dados fictícios):

1. Numa instalação com usuário e alguns doadores, exporte um backup: na [coleção do Postman](postman/README.md), **Login** e **Export backup**, salvando a resposta num arquivo fora do repositório. A exportação ainda não tem tela.
2. Numa instalação **nova**, sem usuário e sem doadores, abra `/setup`, informe o código de configuração e use "Restaurar um backup" com o arquivo e a senha dele.
3. Entre com o usuário e a senha da primeira instalação.

A instalação nova precisa estar sem doadores, e os modos demonstração e desenvolvimento já trazem doadores de exemplo: neles o cartão de restaurar não aparece. Teste no Docker ([`DOCKER.md`](DOCKER.md#recuperação-e-manutenção)).

A Content-Security-Policy e o cache são do nginx: no `npm run dev` eles não valem. Para conferi-los, use o Docker.

## Cookie de sessão e proxy

- **O cookie de sessão é `Secure` por padrão**, ou seja, só viaja por HTTPS. Os perfis `dev` e `test` o liberam para HTTP em `localhost`; o perfil `prod` **não**: rodar `prod` em `http://localhost` não mantém o login (o navegador e o `curl` descartam o cookie). Em produção, use HTTPS.
- **Front e API ficarão na mesma origem.** Atrás do proxy do Docker a API já fica sob `/api` (o proxy tira o prefixo antes de repassar; o app não tem prefixo). O front fica em `/`, servido pelo mesmo proxy. Subdomínios ou domínios separados não são suportados (não há CORS).
- Atrás de um proxy, defina `APP_TRUSTED_PROXIES`; sem ela, todos parecem vir do mesmo endereço e qualquer pessoa consegue bloquear o login do administrador.

## Exemplo de uso

O fluxo completo, em modo demonstração (`APP_PROFILE=test ./mvnw spring-boot:run`, API em `http://localhost:8080`). Todos os comandos abaixo foram executados contra essa API.

**As rotas deste documento são as do app rodado direto, sem o proxy, e por isso não levam `/api`.** No Docker, atrás do proxy, acrescente o prefixo (por exemplo `/api/auth/login`).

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

Se o servidor estiver ocupado verificando outras senhas, a resposta é `503` com `Retry-After`: espere alguns segundos e repita.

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

Os campos e as regras de validação estão na seção 7 do [`docs/PLANO.md`](PLANO.md).

## Perdi a senha

Há três caminhos, do mais simples ao mais drástico:

1. **Lembro a senha:** logado, `POST /auth/password` com `{"currentPassword":"...","newPassword":"..."}` (rota protegida, exige o token CSRF como no passo 4). As outras sessões abertas são encerradas.
2. **Esqueci a senha, tenho o código de recuperação:** na tela, "Esqueci minha senha" no login (`/recuperar-senha`). Pela API, `POST /auth/recovery` com `{"recoveryCode":"XXXX-XXXX-XXXX-XXXX","newPassword":"..."}` (rota pública, sem login). A resposta traz um **código novo, mostrado uma vez**; o usado deixa de valer.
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

**Com Docker:** `docker compose run --rm app reset-admin` (contêiner próprio só para o comando; testado). Use `run`, **não** `exec`: o `exec` abriria uma segunda JVM dentro do contêiner do servidor, com a memória dividida. O comando precisa de terminal (`run` já abre um quando você está num); sem terminal ele recusa. Ele não sobe o servidor, não ocupa porta e não mexe no código de primeiro uso. Detalhes em ["Como rodar com Docker"](DOCKER.md).

# Como rodar os testes

```bash
cd backend
./mvnw test
```

Todos os testes devem passar. Eles usam o perfil `test` (H2 em memória), então não precisam de PostgreSQL.
