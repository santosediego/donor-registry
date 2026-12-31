# Registro de Doadores (Donor Registry)

[![CI](https://img.shields.io/github/actions/workflow/status/santosediego/donor-registry/ci.yml?branch=dev&style=for-the-badge&logo=githubactions&logoColor=white&label=CI)](https://github.com/santosediego/donor-registry/actions/workflows/ci.yml)
[![Versão](https://img.shields.io/github/v/release/santosediego/donor-registry?style=for-the-badge&label=vers%C3%A3o)](https://github.com/santosediego/donor-registry/releases)
[![Licença](https://img.shields.io/github/license/santosediego/donor-registry?style=for-the-badge&label=licen%C3%A7a)](LICENSE)

![Java](https://img.shields.io/badge/Java-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![Liquibase](https://img.shields.io/badge/Liquibase-2962FF?style=for-the-badge&logo=liquibase&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)

## Sobre o projeto

Sistema de registro de doadores de sangue para dias de coleta, com cadastro, busca e consulta de doadores, CSV, dados para o relatório e backup criptografado. É uma API REST com um front-end em construção.

É a **releitura, atualização e melhoria de um antigo projeto meu**, feito para uma ONG. O objetivo é aprender e praticar a **delegação do desenvolvimento a uma IA** (Claude e Claude Code): o código é gerado pelo Claude Code, e eu escrevo os cenários de teste, reviso cada PR e faço todos os merges. O trabalho é dividido em partes, com uma branch e um PR para cada, e os testes são provados quebrando o código de propósito.

## Status

Em desenvolvimento: as **telas do front-end estão sendo feitas** (primeiro acesso, login, recuperação de senha e a lista de doadores, só para leitura). A versão atual aparece no selo acima.

- O estado de cada parte está em [`docs/ROADMAP.md`](docs/ROADMAP.md).
- As versões publicadas ficam em [Releases](https://github.com/santosediego/donor-registry/releases).
- Para ver a evolução em tempo real, acompanhe a branch [`dev`](https://github.com/santosediego/donor-registry/tree/dev).

> [!WARNING]
> A API está na `0.x`, que é instável. Não a exponha na internet sem um proxy com HTTPS na frente (ver ["Cookie de sessão e proxy"](docs/EXECUTAR-LOCAL.md#cookie-de-sessão-e-proxy)).

## O que ele faz

- Cadastro, consulta, edição e exclusão de doadores, com endereço opcional.
- Busca de doadores por nome, CPF e RG.
- Exportação e importação em CSV.
- Primeiro uso protegido por código de configuração.
- Login com sessão no servidor e proteção contra CSRF.
- Troca e recuperação de senha, inclusive por comando no servidor.
- Dados da entidade e logo.
- Dados para o relatório de doadores.
- Backup criptografado e restauração numa instalação nova.
- Banco, API e proxy com o front, com um `docker compose`.

A lista detalhada, com rotas e limites, está em [`docs/FUNCIONALIDADES.md`](docs/FUNCIONALIDADES.md).

## Início rápido (Docker)

Só é preciso ter o Docker com o plugin Compose. Os comandos rodam a partir da raiz do repositório.

1. Copie o modelo de variáveis para `.env` (ele fica fora do Git):

   ```bash
   cp deploy/env/local.env.example .env
   ```

   Para acessar de **outra máquina da rede** (por exemplo, num servidor), use `deploy/env/proxmox.env.example` no lugar de `local.env.example` (porta 80; ver [`docs/DOCKER.md`](docs/DOCKER.md)).

2. Preencha no `.env` a senha do banco (`DB_PASSWORD`). Para gerar uma:

   ```bash
   openssl rand -base64 24
   ```

3. Suba os serviços e confira se `db`, `app` e `proxy` estão `healthy` (o `proxy` leva cerca de 30 segundos, e um `docker compose ps` imediato pode mostrar `starting`):

   ```bash
   docker compose up -d --build
   docker compose ps
   ```

4. Pegue o código de configuração:

   ```bash
   docker compose logs app | grep "Código de configuração"
   docker compose exec app cat /app/data/setup-code.txt     # se o log já rodou
   ```

O banco **sobe vazio**, sem doadores de exemplo. Com o código, faça o primeiro acesso na tela: no modelo local, `http://localhost:8080` pede o código, cria o usuário (o administrador) e mostra o código de recuperação. Depois, a mesma página leva ao login e à recuperação da senha. A API responde em `/api`, e o primeiro acesso também pode ser feito por ela, com a [coleção do Postman](docs/postman/README.md) ou o `curl` do ["Exemplo de uso"](docs/EXECUTAR-LOCAL.md#exemplo-de-uso).

Portas, variáveis, outros ambientes e como parar estão em [`docs/DOCKER.md`](docs/DOCKER.md).

## Dados fictícios

> [!WARNING]
> Todos os dados de exemplo, de teste e de documentação deste repositório são **fictícios**.

## Segurança em resumo

- O acesso pela aplicação é protegido por login, sessão e CSRF.
- Os dados **não são cifrados no banco**: quem tiver acesso ao servidor ou ao banco tem acesso a tudo.
- Não exponha o PostgreSQL na rede, proteja o `.env` e use disco cifrado no servidor.
- O backup é cifrado, mas a senha dele não é recuperável. Use HTTPS na frente do sistema.
- Quem instala e opera o sistema é responsável por proteger os dados dos doadores.

O texto completo, inclusive o que os logs registram, está em [`docs/SEGURANCA.md`](docs/SEGURANCA.md).

## Limitações conhecidas

- Sem 2FA (está no backlog).
- Um único administrador.
- A restauração do backup só funciona numa instalação nova, sem administrador e sem doadores.
- O HTTPS não vem pronto: há só o modelo [`deploy/nginx/https.conf.example`](deploy/nginx/https.conf.example).
- As sessões ficam em memória (decisão de projeto): reiniciar o servidor desloga.
- Testado em Linux local e em LXC do Proxmox; **ainda não testados**: VPS com HTTPS e Windows.

## Documentação

- [`docs/EXECUTAR-LOCAL.md`](docs/EXECUTAR-LOCAL.md): como subir a API e o front sem Docker, com exemplo de uso, senha perdida e testes.
- [`docs/DOCKER.md`](docs/DOCKER.md): como rodar com Docker, por ambiente, com manutenção e logs.
- [`docs/SEGURANCA.md`](docs/SEGURANCA.md): o que o sistema protege, o que não protege e o que os logs registram.
- [`docs/VERSIONAMENTO.md`](docs/VERSIONAMENTO.md): o papel de cada branch e como lançar uma versão.
- [`docs/FUNCIONALIDADES.md`](docs/FUNCIONALIDADES.md): a lista detalhada do que a API faz.
- [`docs/PLANO.md`](docs/PLANO.md): visão geral, decisões de projeto, modelagem, regras da API e backlog.
- [`docs/ROADMAP.md`](docs/ROADMAP.md): as partes do projeto e o estado de cada uma.
- [`docs/postman/`](docs/postman/README.md): a coleção do Postman da API e como usá-la.
- [`docs/design/`](docs/design/): protótipos de tela em HTML, referência visual para as telas do front-end (não são código de produção).
- [`THIRD-PARTY-NOTICES.md`](THIRD-PARTY-NOTICES.md): licenças do que é distribuído com o front.
