# Registro de Doadores (Donor Registry)

Sistema web para uma ONG cadastrar doadores (dados pessoais e de saúde: CPF, tipo sanguíneo), buscar, exportar CSV, gerar relatório e fazer backup. Roda local ou hospedado. Repositório **público**, feito do zero.

O autor (Diego) usa este projeto para **aprender a delegar desenvolvimento à IA**. Ele sabe Java/Spring, é testador manual (QA) e escreve pouco código de teste automatizado. Ele revisa e faz o merge de tudo.

## Como conversar com o Diego

- **Responda e explique sempre em português do Brasil.** Código, nomes e commits seguem a seção "Idioma".
- Ao usar um conceito ou ferramenta nova, explique em 2 a 4 linhas **o que é e por que está sendo feito assim**. Diego quer entender para reaplicar sozinho.
- Se o pedido ou o plano parecer errado, ambíguo ou contraditório, **diga antes de implementar**. Diego prefere ser contestado a ser agradado.

## Onde está o quê

- `docs/ROADMAP.md`: as partes do projeto e o estado de cada uma. O que fazer agora vem sempre no prompt (uma parte por vez).
- `docs/PLANO.md`: visão geral, decisões e backlog. É referência, não lista de tarefas. Leia só a seção relevante. **Se conflitar com este arquivo, vale este arquivo.** Ele usa nomes em português (`Doador`, `Endereco`), que aqui são `Donor`, `Address`, e cita MapStruct, que não usamos.
- `docs/design/*.dc.html`: protótipos das telas, referência de visual e textos (só quando chegarmos ao front). Não são código de produção.
- `backend/` (Spring Boot) e `frontend/` (React).

## Como trabalhamos

- **Uma parte por vez.** Faça só o que o prompt pede, sem antecipar o que vem depois (nada além do pedido: CSV, backup ou front "já que está aqui"). Terminou: abra o PR e pare.
- **Antes de codar, apresente um plano curto** (arquivos que vai criar ou alterar, e por quê) e espere o ok do Diego.
- **Commits pequenos**, um propósito cada, Conventional Commits em inglês com escopo: `feat(donor): add Donor entity`. Mantenha o trailer `Co-Authored-By`.
- **Não misture** atualização de dependência com mudança de funcionalidade.
- **Dependência nova: pergunte antes.** Só licença permissiva (MIT, Apache 2.0, BSD). Nada CC BY-NC, GPL, nem lista ou dicionário de terceiros embutido. Não usamos Lombok nem MapStruct.
- **Testes:** padrão AAA (Arrange, Act, Assert), nome que descreve o comportamento. Entram na mesma parte da funcionalidade que testam.
- **Descrição do PR em português**, com: o que mudou, por quê, alternativa descartada (se houve), como testar e o que ficou de fora de propósito.
  - Na seção "Exercício de quebrar o código" do PR, a tabela segue o modelo da mesma seção do PR #19 (só essa tabela, não o resto da descrição). Nomes de arquivos, classes e métodos aparecem completos, sem siglas (nunca abreviar `FirstUseService` para FUS). Mantenha as crases e a mudança concreta na coluna "Alteração". A coluna 'Deve falhar' lista todos os testes que falharam com a suíte completa, com [N casos] quando um método falhar mais de uma vez, como no PR #19.
  - Para gravar ou corrigir a descrição de um PR use `gh api -X PATCH repos/<dono>/<repo>/pulls/<n> -F body=@arquivo.md`, porque `gh pr edit` falha neste repositório (API antiga de "Projects classic").

## Git

- `main` = produção; `dev` = integração. As duas só recebem código por PR.
- Branch por parte, saindo da `dev`: `ia/part-NN-short-description`. PR de volta para a `dev`.
- **Todo commit** e o título do PR em Conventional Commits, em inglês (ex.: `feat(donor): add Donor entity`): o release-please lê os commits um a um. O "Parte N" vai na descrição do PR. PR de `dev` para `main` tem título `chore:`.
- **Nunca** faça push direto em `main` ou `dev`, force push, nem merge de PR. Quem faz merge é o Diego.
- O repositório usa **só merge commit** (sem squash nem rebase). No merge, o Diego apaga a descrição do merge commit, para a mudança não sair duplicada no `CHANGELOG.md`.
- A `main` só recebe PR da `dev`. **Exceção:** o PR de release, que o release-please abre da branch dele direto para a `main`.

## Versionamento

- Versionamento semântico (`MAJOR.MINOR.PATCH`). A versão vive **só no `pom.xml`**. Enquanto for `0.x`, a API é considerada instável.
- **Não altere a versão, crie tags nem edite `CHANGELOG.md` na mão.** O release-please faz isso (passo a passo em `docs/VERSIONAMENTO.md`).
- O tipo do commit decide a versão, então use o tipo certo: `fix:` = patch, `feat:` = minor; `feat!:` ou rodapé `BREAKING CHANGE:` = minor enquanto for `0.x` (major a partir da `1.0.0`). `docs:`, `test:`, `refactor:`, `chore:`, `build:` e `ci:` não geram versão. Não rotule funcionalidade nova como `chore:`.

## Idioma

- **Inglês:** código, entidades, campos, pacotes, branches e commits (`Donor`, `birthDate`). `cpf` e `rg` ficam como estão (termos brasileiros).
- **Português do Brasil:** tudo que o usuário final lê (mensagens de validação e de erro da API, textos da tela), descrição dos PRs e a pasta `docs/`.
- Arquivos em UTF-8.

## Convenções do backend (estilo do autor)

- Java LTS, Spring Boot, JPA, Liquibase (YAML), PostgreSQL. Versões ficam no `pom.xml`; não mude sem pedir. Pacote base `com.santosediego.donorregistry`.
- **Pacotes por funcionalidade** (`donor`, `auth`, `backup`, `settings`, `report`), cada um com subpacotes por camada conforme precisar: `config`, `dto`, `entities` (com `enums`), `repositories`, `resources`, `services` (com `exceptions` e `validation`). Na raiz fica só o de uso geral: `config` (limite do corpo e caractere nulo), `resources.exceptions` (o `ResourceExceptionHandler` e as respostas de erro genéricas), `services.exceptions` (as exceções lançadas pelo `config`) e `DonorRegistryApplication`.
- **Controladores se chamam `Resource`** (`DonorResource`), não `Controller`. Serviços: `DonorService`. Repositórios: `DonorRepository`.
- **Sem Lombok e sem MapStruct:** construtores, getters e setters escritos à mão. O DTO tem um construtor que recebe a entidade (`new DonorDTO(entity)`), e o service tem um método `copyDtoToEntity`.
- **Injeção por construtor** (não use `@Autowired` em atributo). Entidade nunca sai direto na API: use DTO.
- Listagens: `Page<DTO> findAllPaged(Pageable, filtros)`; o `Resource` recebe `page`, `size`, `direction`, `orderBy`.
- **Tabelas** se chamam `tb_` + nome (`tb_donor`), com colunas em `snake_case`. A entidade guarda o enum como `String` com o código curto (`id`), sem conversor JPA.
- **`createdAt` e `updatedAt`** (`Instant`) usam `@PrePersist` e `@PreUpdate`. `Instant` é gravado como `TIMESTAMP` sem fuso, em UTC (`hibernate.jdbc.time_zone=UTC`).
- **Erros:** exceções de serviço (`ResourceNotFoundException`, `DatabaseException`, ...) tratadas num `@ControllerAdvice` (`ResourceExceptionHandler`) que devolve `StandardError`; validação de campos devolve `ValidationError` com 400.
- **Endereço é opcional:** o doador pode não ter endereço (relação 1:1 opcional).
- **Enums:** código curto e descrição em português (campos `id` e `description`, mais o método estático `fromId`), persistidos como texto, nunca ordinal.
- **Properties:** `application.properties` + perfis `test` (H2 em memória, `MODE=PostgreSQL`), `dev` e `prod` (PostgreSQL). O perfil padrão é `dev`; os testes ativam `test` com `@ActiveProfiles("test")`. **Sem valor padrão para segredo ou senha** em nenhum perfil com PostgreSQL (o H2 em memória do perfil `test` usa `sa` e senha vazia): se faltar variável de ambiente, a aplicação falha ao subir (a mensagem de erro pode ser indireta; ver `.env.example`). `spring.jpa.open-in-view=false`.
- **Banco:** só Liquibase, também nos testes (o perfil `test` não desliga o Liquibase). Arquivos numerados (`001-create-donor-table.yaml`), incluídos no `db.changelog-master.yaml`; dados de exemplo em changeSet com contexto `dev`/`test`, nunca em `prod`. Desde a tag `v0.1.0`, um changeSet aplicado nunca é editado: toda mudança de esquema entra num changeSet novo. Schema `public` padrão. Sem `columnDefinition` específico de banco. Dados de exemplo: sem id informado (o banco gera), created_at fixo em UTC, CPFs fictícios válidos, contexto dev,test.
- **Convenção de ordem das colunas** (uma convenção, não uma regra rígida): (1) identificação (`id` e o que identifica a linha); (2) dados, dos mais "orgânicos" ou identificadores aos mais acessórios (tipo sanguíneo e peso antes de estado civil e telefone); (3) chaves estrangeiras; (4) colunas técnicas (como `singleton`); (5) `created_at` e `updated_at`. Sem datas, a tabela termina no último grupo que tiver. Desde a tag `v0.1.0`, a ordem das colunas existentes não se mexe, e coluna nova entra por um changeSet novo, no fim da tabela (o `ADD COLUMN` do PostgreSQL não insere no meio, nem antes das datas).
- **Frontend:** React + TypeScript + Vite em `frontend/`, servido pelo nginx do proxy, na mesma origem da API. **Use `npm`** (o mais usado: mais documentação, melhor suporte no CI e nenhum passo extra de instalação). Instale com `npm ci`; os scripts de instalação das dependências ficam desligados (ver `docs/SEGURANCA.md`).
- **Pastas do front (`frontend/src/`):** cada funcionalidade fica em `features/<nome>/`, com o teste ao lado; `api/` é o único lugar que fala com a rede e `components/` é plana. `features/` importa de `components/` e `api/`; `components/` e `api/` **nunca** importam de `features/`.

## Segurança e privacidade

- Este repo é público e o sistema guarda dados sensíveis. **Nenhum dado real** no código, testes, exemplos ou histórico: nada de nome da ONG, logo, telefone ou CPF de pessoa real. Dados de exemplo são fictícios.
- Nenhum segredo no repositório. `.env` no `.gitignore`; deixe um `.env.example` sem valores reais.
- Não escreva CPF, senha ou token em log.
  - Valores de colunas (CPF, hash, nome de usuário) não aparecem em exceção nem em log; use o id.

## Comandos

Rode a partir de `backend/`. Use o Maven Wrapper (`./mvnw`, ou `mvnw.cmd` no Windows), não um Maven instalado.

- Testes do backend: `./mvnw test`
- Subir o backend em dev: `./mvnw spring-boot:run` (PostgreSQL local; exige `backend/.env` preenchido a partir do `.env.example`, com `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`)
- Subir para demonstração, sem PostgreSQL: `APP_PROFILE=test ./mvnw spring-boot:run` (H2 em memória, porta 8080)
- Comando de redefinição do administrador (perdeu a senha e o código; a senha é pedida no terminal, nunca como argumento): `java -jar target/donor-registry-<versão>.jar reset-admin`, com as mesmas variáveis de ambiente do servidor. Detalhes na seção "Perdi a senha" de `docs/EXECUTAR-LOCAL.md`.
- Docker (a partir da raiz do repositório; `.env` copiado de `deploy/env/*.env.example`): subir `docker compose up -d --build`; derrubar `docker compose down` (**`-v` apaga os dados**; use sempre um nome de projeto próprio nos testes: `docker compose -p donor-registry-test ...`); logs `docker compose logs app`; código de primeiro uso `docker compose exec app cat /app/data/setup-code.txt`; com o banco publicado para desenvolvimento `docker compose -f compose.yaml -f compose.dev.yaml up -d`
- `reset-admin` no Docker (contêiner próprio, nunca `exec`; precisa de terminal): `docker compose run --rm app reset-admin`
- Build: `./mvnw clean package` (roda os testes e gera o jar em `backend/target/`)

Rode a partir de `frontend/` (Node 24.15 ou mais novo; a imagem e o CI usam o do `.nvmrc`):

- Instalar: `npm ci`
- Desenvolvimento, com o app no `./mvnw`: `npm run dev`
- Conferir: `npm run lint`, `npm run typecheck`, `npm test` e `npm run build`

## Antes de abrir o PR

1. Build ok e o projeto sobe (rode e confira, não suponha).
2. Nenhum segredo ou dado real no diff.
3. Só o escopo da parte; nada de "já aproveitei e".
4. Descrição do PR completa.
