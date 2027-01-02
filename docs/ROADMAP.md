# Roadmap

Uma parte por vez. Marque `[x]` quando o PR da parte for aprovado e mergeado na `dev`. O "pronto quando" é o critério que o Diego usa para aprovar.

## Trilha atual

- [x] **0. Preparar o repositório** (sem IA): LICENSE (MIT), `CLAUDE.md`, `docs/`, branches `main` e `dev`, proteção das duas.
- [x] **1. Criar o projeto:** esqueleto Spring Boot em `backend/` gerado pelo Spring Initializr.
  - Pronto quando: o build passa e a seção "Comandos" do `CLAUDE.md` está preenchida com comandos reais.
- [x] **2. Configurar:** Liquibase, properties (principal, `test`, `dev`, `prod`) e `.env`.
  - Perfil `dev` com PostgreSQL local; URL, usuário e senha vêm de variáveis de ambiente (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`), carregadas de `backend/.env` via `spring.config.import`. Perfil `test` com H2 em memória (`MODE=PostgreSQL`) e Liquibase ligado. Perfil `prod` só com variáveis de ambiente, sem valor padrão.
  - O console do H2 fica até o fim da Parte 4, ligado só no perfil `test`; depois sai do `pom.xml` (é superfície desnecessária num sistema com dados sensíveis).
  - Pronto quando: `./mvnw test` passa com o Liquibase rodando em H2; `APP_PROFILE=test ./mvnw spring-boot:run` sobe e o `/h2-console` mostra `databasechangelog` e `databasechangeloglock`; `APP_PROFILE=prod ./mvnw spring-boot:run` sem variáveis falha ao subir; o `dev` (PostgreSQL) sobe com o `.env` preenchido; `.env` está no `.gitignore` e existe `.env.example` sem valores reais.
- [x] **3. Entidades:** `Donor`, `Address` e enums, com os changeSets do Liquibase.
  - [x] **3.1** `Donor`, enums e changeSet `001`. Pronto quando: `./mvnw test` passa com o `ddl-auto=validate` rodando contra a tabela `tb_donor` criada pelo Liquibase, e o `/h2-console` mostra `TB_DONOR` com a restrição única do `cpf`.
  - [x] **3.2** `Address` (1:1 opcional com `Donor`; `Address` é o lado dono, com `donor_id`) e changeSet `002`. Pronto quando: `./mvnw test` passa com o `ddl-auto=validate` contra as tabelas criadas pelo Liquibase; o `/h2-console` mostra `TB_ADDRESS` com `DONOR_ID` obrigatório e único e a chave estrangeira para `TB_DONOR` (`ON DELETE CASCADE`), `TB_DONOR` sem mudanças, e o `DATABASECHANGELOG` com 2 registros.
  - [x] **3.3** Dados de exemplo (changeSets `003-seed-donors` e `004-seed-addresses`, contexto `dev,test`, autor `santosediego`): 16 doadores fictícios (nomes de ficção científica, CPFs fictícios válidos, os 10 tipos sanguíneos, os 3 gêneros, campos opcionais nulos em alguns) e 10 endereços, deixando 6 doadores sem endereço. Sem `id` informado (o banco gera); o `donor_id` vem de subconsulta pelo CPF. `created_at` é `NOT NULL` e o Liquibase não passa pelo `@PrePersist`, então é informado com valor fixo em UTC; `updated_at` fica nulo. Pronto quando: `./mvnw test` passa com os dados carregados; `APP_PROFILE=test ./mvnw spring-boot:run` sobe e o `/h2-console` mostra `TB_DONOR` com 16 linhas, `TB_ADDRESS` com 10 e 6 doadores sem endereço; com `APP_PROFILE=test` e `SPRING_LIQUIBASE_CONTEXTS=prod` as duas tabelas ficam vazias e o `DATABASECHANGELOG` tem só os registros 001 e 002; o `dev` (PostgreSQL) sobe com os dados, verificado pelo Diego.
- [x] **4. CRUD de doador:**
  - [x] **4.1** Criar e buscar por id, com DTOs, validações e tratamento global de exceções (`StandardError`, `ResourceNotFoundException`, `ResourceExceptionHandler`). Conferir também o `createdAt` contra o relógio. Pronto quando: o POST cria, o GET por id devolve o doador e um id inexistente devolve 404 no formato padrão.
  - [x] **4.2** Listagem paginada com busca por nome, CPF e RG (`GET /donors`). Pronto quando: a busca pagina, ordena e filtra; a busca usa `LEFT JOIN` com projeção direta no DTO (não `LEFT JOIN FETCH`), então doador sem endereço aparece nos resultados, sem consultas em excesso (N+1): uma página gera 2 consultas (dados e contagem).
  - [x] **4.3** Atualizar e excluir (`PUT /donors/{id}` com substituição completa e `DELETE /donors/{id}` definitivo). Decisões em `docs/PLANO.md`, seção 7. Pronto quando: o PUT e o DELETE funcionam nos dois bancos; o CPF próprio não gera 409; os três casos de endereço (criar, alterar no lugar, remover) funcionam sem violar a unicidade de `donor_id`; `updatedAt` reflete alteração de doador ou de endereço; a exclusão devolve 204 e depois 404, sem deixar endereço órfão; e o roteiro de Postman escrito pelo Diego passa de ponta a ponta.
- [x] **5. Testes (AAA):** cenários escritos pelo Diego, implementados pela IA. Dividida em três níveis.
  - [x] **5.1 Unitários puros** (sem Spring, sem banco, sem mocks): `DonorSearchQueries.likePattern` e `rgPattern`; códigos dos enums (`fromId`) e seus casos de erro; `ACCENTED` e `PLAIN` (em `DonorSearchQueries`) têm o mesmo tamanho, senão o `TRANSLATE` remove caracteres sem avisar.
  - **5.2 API** (`@SpringBootTest` + MockMvc, perfil `test`, H2). Dividida em três rodadas, cada uma com o seu PR:
    - [x] **5.2a: `POST /donors` e `GET /donors/{id}`**, mais a infraestrutura de teste de API (reaproveitada nas rodadas seguintes). Candidatos:
      - `address` igual a `{}` devolve 400 listando os seis campos obrigatórios; `address` nulo passa.
      - Validação do nome nos limites: 1 caractere recusa, 2 aceita, 120 aceita, 121 recusa; espaços nas pontas e só espaços (**comportamento atual a descobrir**).
      - `birthDate` inválida (ex.: `2030-13-45`) cai no tratamento de corpo inválido (400).
      - `birthDate` no futuro devolve 400 de validação.
      - `Instant` da resposta do POST vem com nanossegundos e o do GET com microssegundos (considerar truncar ao gravar).
    - [x] **5.2b: `PUT /donors/{id}` e `DELETE /donors/{id}`.** Candidatos:
      - Atualizar sem mudar o CPF não devolve 409; CPF de outro doador devolve 409.
      - Endereço: criar, alterar e remover pelo PUT; campo opcional omitido no PUT vira nulo, sem 500.
      - Excluir doador inexistente devolve 404; excluir doador apaga o endereço; alterar só o endereço atualiza `updatedAt`.
      - `PUT` sem `bloodType` apaga o tipo (PUT é substituição completa).
      - `PUT` idêntico com peso `70` e `70.0` não muda `updatedAt`; idem com `complement` `""` contra nulo.
      - `Instant` da resposta do PUT vem com nanossegundos e o do GET com microssegundos.
      - No PUT, o corpo pode trazer `id`, `createdAt` e `updatedAt`: a API os ignora.
      - PUT que muda o CPF para um CPF livre grava o novo e libera o antigo.
      - Fallback da restrição única do banco devolve 409 quando a checagem prévia de CPF não enxerga o duplicado (POST e PUT).
      - `tb_address` não tem `NOT NULL` nas colunas obrigatórias do endereço: a validação do DTO é a única trava (avaliar `NOT NULL` no banco).
      - Silenciar os avisos do Mockito/agente dinâmico do Java 25 (configurar o agente no Maven).
    - [x] **5.2c: `GET /donors` (listagem, busca, paginação e ordenação).** Candidatos:
      - Busca por RG ignora pontuação (`00000.199` acha `MG-00.000.199`; `.` não acha ninguém).
  - **5.3 PostgreSQL com Testcontainers** (não feita; só se mexermos na busca ou na ordenação): busca sem acento só se prova com banco.
    - Candidato: ordenação por `name` com acento, hífen e maiúscula pode diferir entre H2 e PostgreSQL (collation); só se prova com banco.
  - Pronto quando: cada cenário das partes 5.1 e 5.2 tem teste (a 5.3 fica fora, ver acima), e o Diego provou que cada teste falha quando o código é quebrado de propósito.
- [x] **6. CI:** GitHub Actions rodando build e testes em todo PR, como verificação obrigatória na proteção das branches.
  - Pronto quando: um PR com teste quebrado fica bloqueado para merge.
- [x] **7. Autenticação:** um único administrador, sessão com cookie (decisões em `docs/PLANO.md`, seção "Autenticação"). Dividida em oito partes, cada uma com o seu PR e os seus testes junto.
  - [x] **7.1 Usuário:** tabela, entidade, senha com hash e restrição de administrador único. Sem endpoint, sem login, sem Spring Security ativo.
  - [x] **7.2a Primeiro uso: código de configuração:** geração, arquivo, log de inicialização e limite de tentativas. Sem endpoint.
  - [x] **7.2b Primeiro uso: administrador:** endpoints de primeiro uso, criação do administrador, fechamento (404) depois do primeiro administrador e teste de corrida.
  - [x] **7.3 Login:** login, logout, sessão e limite de tentativas.
  - [x] **7.4 Acessos:** proteção das rotas (logado entra, não logado recebe 401), CSRF e adaptação dos testes anteriores (que passam a receber 401 sem login).
  - [x] **7.5a Alterar senha:** alterar a senha logado e encerrar as outras sessões.
  - [x] **7.5b Código de recuperação:** gerado com o administrador, mostrado uma vez, redefinir a senha pelo código.
  - [x] **7.5c Comando de redefinição:** comando no terminal do servidor e README final da autenticação.
- [x] **8. Versionamento** (depois da primeira versão utilizável): SemVer automatizado com release-please (gera o PR de release, o `CHANGELOG.md`, a tag `vX.Y.Z` e o GitHub Release a partir dos commits). Decisões em `docs/PLANO.md`, seção "Versionamento (Parte 8)".
  - Pronto quando, em duas fases: (1) a configuração, o workflow e a documentação do release-please estão na `dev`, validados; (2) depois do PR `dev` → `main`, o PR de release é aberto e, ao ser mergeado, cria a tag, o `CHANGELOG.md` e o GitHub Release (primeiro alvo: `0.1.0`). A parte só vira `[x]` quando o release existir. **Feito:** `v0.1.0` publicada em 2026-12-23.
- [x] **9. Configurações da entidade:** os dados da entidade que o relatório vai imprimir, como configuração e fora do código (decisões em `docs/PLANO.md`, seção "Configurações da entidade").
  - [x] **9a Nome, telefone e e-mail (backend):** tabela de linha única, `GET` e `PUT /settings`, no pacote `settings`. Pronto quando: o administrador logado lê e grava os três; sem login recebe 401; uma recusa não grava nada; nome e contato não vão para o log.
  - [x] **9b Logo (backend):** `PUT`, `GET` e `DELETE /settings/logo`, só PNG e JPEG de até 1 MB, guardado no banco. Pronto quando: o administrador logado envia, lê e remove o logo; o tipo é decidido pelos bytes; uma recusa não altera o logo que existia; `GET /settings` informa `hasLogo` sem ler a imagem; o nome do arquivo e os bytes não vão para o log.
  - [x] **9c UF do endereço (backend):** enum `State` com as 27 unidades federativas. Pronto quando: o `POST` e o `PUT` de doador só aceitam como UF uma das 27 siglas, exatas e em maiúsculas; qualquer outra dá 400 no formato padrão, listando as siglas válidas, e não grava nada; o JSON, o banco e as rotas não mudam; doadores antigos com UF inválida continuam legíveis e exportáveis, e só deixam de ser editáveis até a UF ser corrigida.

- [x] **10. CSV:** levar doadores de uma instalação para outra e abrir no Excel (decisões em `docs/PLANO.md`, seção "CSV").
  - [x] **10a Exportação (backend):** `GET /donors/export` com todos os doadores. Pronto quando: o administrador logado baixa o CSV (BOM, `;`, cabeçalho em português, máscaras, campos ausentes vazios); sem login recebe 401; nada é gravado em disco; nenhum dado pessoal vai para o log.
  - [x] **10b Importação (backend):** importar só quem ainda não existe, tudo ou nada, com os erros por linha. Pronto quando: o arquivo exportado é reimportável sem perda.
- [x] **11. Relatório (backend):** os dados do relatório de doadores; o front monta o A4 e imprime (decisões em `docs/PLANO.md`, seção "Relatório (Parte 11)").
  - Pronto quando: o administrador logado obtém os ids de todos os resultados de uma busca (até 500, com a mesma regra de busca da listagem) e, com uma lista de até 500 ids, obtém os dados do relatório: a entidade (nome, telefone, e-mail, se tem logo), a data de emissão e os doadores com todos os campos e o endereço completo, ordenados por nome, numa única consulta; ids repetidos são unidos, os que não existem mais vão em `notFound`, e qualquer pedido fora das regras recebe 400; sem login, 401; sem o token, 403; nada é gravado em disco; nenhum dado pessoal vai para o log; o pacote `report` não é referenciado por ninguém, e o `settings` segue independente; e cada grupo de testes novo foi visto falhando com uma alteração proposital.
- [x] **12. Endurecimento da API:** fechar três pendências de segurança do backlog, todas em código que já existe (o fluxo é sempre: teste que falha, conserto, teste que passa).
  - Pronto quando: texto com o caractere nulo (`U+0000`), em qualquer entrada de fora, recebe 400 e nunca chega ao banco, e texto válido não muda; o token CSRF só vale quando vem no cabeçalho `X-XSRF-TOKEN`, e um multipart sem login e sem o cabeçalho não tem o corpo lido; todo corpo que não seja multipart e passe de 64 KiB recebe 413 no formato padrão, inclusive nas rotas públicas e em corpo enviado em pedaços, sem tocar nos limites do upload; nenhum contrato de entrada válida mudou e nenhum teste existente foi alterado; e cada item foi visto falhando antes do conserto e cada grupo de testes novo foi visto falhando com uma alteração proposital.
- [x] **13. Backup criptografado (backend):** arquivo da aplicação (JSON versionado dentro de um envelope criptografado), exportado pelo administrador logado com uma senha própria do backup e restaurado só numa instalação nova, na tela de primeiro uso (decisões em `docs/PLANO.md`, seção "Backup criptografado (Parte 13)").
  - Pronto quando: o administrador logado exporta um arquivo criptografado com uma senha própria, que não contém texto legível, e uma instalação nova o restaura na tela de primeiro uso (só com o código de primeiro uso, e só sem administrador), deixando o sistema idêntico e pronto para uso; senha errada, arquivo alterado, truncado ou de outro tipo, versão mais nova e parâmetros forjados são recusados sem alterar nada; a rota pública não lê o arquivo antes de checar o código e respeita o limite de tamanho; nenhum teste existente foi enfraquecido; e cada grupo de testes foi visto falhando com uma alteração proposital, tudo registrado no PR.
  - **Resolvido na Parte 14:** o proxy tem um `location` para `POST /setup/restore` com `client_max_body_size 17m`, e o compose sobe com o perfil `prod`, sem os doadores de exemplo.
  - **O que o front precisa saber:** (1) o download é por `POST /backup/export` (corpo com `password` e `confirmation`), então `fetch` e `Blob`, não um link; (2) digitar a senha **duas vezes** e mostrar, antes de gerar, que **sem a senha não há como recuperar o arquivo** (e que ela não é a senha do login); (3) a tela de primeiro uso oferece "Restaurar backup" quando `GET /setup/status` devolver `canRestore: true`, pedindo o código de primeiro uso, a senha do backup e o arquivo; o corpo é `application/octet-stream` com 2 bytes do tamanho da senha em UTF-8 (big-endian), a senha e o arquivo, e o código vai em `X-Setup-Code` (nunca em multipart); (4) erros: 403 código errado (`attemptsLeft`), 429 bloqueio (`Retry-After`), 404 sistema já configurado, 409 já tem doadores, 400 "senha incorreta ou arquivo alterado", 422 versão mais nova ou dados inválidos (`errors`); (5) depois de restaurar vai para o login (a restauração não abre sessão).
- [x] **14. Docker (banco, backend e proxy):** um `docker compose` com PostgreSQL, o backend e um proxy (nginx), a mesma imagem em vários ambientes (local, LXC do Proxmox, VPS) e só o `.env` muda (decisões em `docs/PLANO.md`, seção "Docker (Parte 14)").
  - Pronto quando: `docker compose up` num volume vazio sobe banco, app e proxy na ordem certa e o fluxo completo (primeiro uso, login, doadores, logo, CSV, relatório, backup e restauração) funciona pelo proxy; os dados sobrevivem a `down`/`up` e somem só com `down -v`; o banco não é alcançável de fora; o app enxerga o IP real do cliente e ignora `X-Forwarded-For` falso; os limites de corpo do proxy (17 MB na restauração) funcionam; o contêiner roda sem privilégio e dentro do limite de memória; os segredos ficam fora do Git; `./mvnw test` continua passando sem mudança nos testes.
- [x] **15. Logs sem dados pessoais:** nenhum dado pessoal no que o `docker compose logs` mostra (nginx, PostgreSQL e app); decisões em `docs/PLANO.md`, seção "Logs sem dados pessoais (Parte 15)".
  - Pronto quando: os roteiros L-1 a L-10 rodaram no compose de teste, com o antes (vazamento visto) e o depois (log limpo) no PR; nenhum CPF, RG, nome, senha, código ou texto de busca aparece em `proxy`, `db` ou `app`, ou o que sobrar está dito como limite conhecido; o log continua útil para operar; existe um teste que impede a volta do vazamento no que o JUnit alcança; `./mvnw test` e o CI passam.
- [x] **16a. Coleção do Postman e pente fino no README:** a coleção da API no repositório e o `README.md` de acordo com o ROADMAP e o PLANO. Só documentação e arquivos de apoio.
  - Pronto quando: a coleção `docs/postman/donor-registry.postman_collection.json` está no repositório, com os nomes combinados, `host` e `donorId` como variáveis, corpos corretos, casos de validação numa pasta própria, sem nenhum segredo, e o fluxo foi executado de verdade contra o compose de teste; o `docs/postman/README.md` explica como usá-la, inclusive a montagem do corpo da restauração; o `.gitignore` impede arquivos de *environment*; o README não contradiz mais o ROADMAP nem o PLANO; `./mvnw test` continua com a mesma contagem, sem alteração de teste; o CI está verde; e o projeto `donor-registry` do compose não foi tocado.
- [x] **16b. Arrumação:** nenhuma funcionalidade nova: CI que constrói a imagem, script de conferência de logs, pendências do backlog (limites do nome, ordem de `errors`, `canRestore` no README, `spring-boot-h2console`), selo do CI e Dependabot.
  - Pronto quando: existe um job de CI que constrói a imagem e valida o compose, verde e provado também com uma quebra de propósito; existe um script de conferência de logs provado nos dois sentidos (detecta e não dá falso alarme), sem dado pessoal dentro dele; os limites do nome e a ordem de `errors` têm testes que prendem o comportamento (com os 4 mutantes); o `h2console` tem decisão registrada e aplicada; o selo do CI e o Dependabot estão no ar; o README tem a frase sobre `canRestore`; a 16a está `[x]` e a 16c está listada; `./mvnw test` passa com a contagem nova (embaralhado) e o CI está verde; o projeto `donor-registry` do compose não foi tocado.
- [x] **16c. Liquibase:** organizar os changelogs (tabelas primeiro, seeds por último, endereços coerentes com cada doador e `CHECK` em `gender`, `marital_status` e `blood_type`; a UF fica sem `CHECK`).
  - Pronto quando: os changelogs estão em ordem (tabelas primeiro, seeds por último), com o `006` dobrado no arquivo da conta e um changeSet por arquivo; o esquema do PostgreSQL é idêntico ao de antes (exceto os três `CHECK` aprovados); os endereços de exemplo combinam com cada doador, sem mexer nos outros dados nem na ordem; o `prod` continua sem seeds; a atualização com dados via backup e restauração foi feita de verdade e documentada; o README avisa que, até a primeira versão, mudar changeSets exige recriar o banco; `./mvnw test` passa com a contagem esperada (embaralhado) e o CI está verde; a 16b está `[x]`; o projeto `donor-registry` do compose não foi tocado.
- [x] **16d. Pacote `donor`:** organizar o código do doador por funcionalidade. Refatoração pura: nenhum comportamento muda.
  - Pronto quando: o código do doador (DTOs, entidades e enums, repositórios, serviços, resources e as exceções que são dele) está em `donor`, com os testes espelhando; na raiz ficam só `config`, as classes gerais de erro, o `ResourceExceptionHandler` e a aplicação; `git mv` preservou o histórico; cada arquivo movido só mudou em `package` e `import` (e nas duas consultas JPQL do `DonorRepository`); `donor` não referencia `auth`, `backup`, `settings` nem `report` (o teste novo prende isso e os mutantes provam); a imagem sobe no compose de teste sem erro de escaneamento; `./mvnw clean package` passa (embaralhado) com a contagem anterior mais os testes novos e o CI está verde; `CLAUDE.md` e `PLANO` descrevem a estrutura nova; a 16c está `[x]`; o projeto `donor-registry` do compose não foi tocado.
- [x] **17. README como vitrine e manuais em `docs/`:** o `README.md` fica curto e apresenta o projeto; os manuais vão para `docs/`. Só documentação e comentários de um workflow.
  - Pronto quando: o README tem cerca de 100 a 130 linhas e nove badges; todo o texto antigo existe em algum destino, só com as edições combinadas; nenhum link ou âncora quebrado, provado também com uma quebra de propósito; os badges respondem 200; o início rápido funciona num projeto de compose isolado, sem tocar no stack em uso; só arquivos `.md` e comentários do `release-please.yml` mudaram; nenhum commit entra no CHANGELOG; o CI está verde.
- [x] **18. Ambientes testados e limite de memória do app:** registrar o que foi testado (Linux local e LXC do Proxmox) e medir o consumo de memória do app sem swap para decidir o padrão de `APP_MEM_LIMIT` (decisões em `docs/PLANO.md`, seção "Ambientes testados e limite de memória (Parte 18)").
  - Pronto quando: os documentos registram o LXC como testado, com os números reais, e VPS e Windows como não testados; o README diz qual modelo usar para acessar de outra máquina; o padrão do limite de memória foi decidido pela medição; nenhum link ou âncora quebrado; o CI está verde; o projeto `donor-registry` do compose não foi tocado.
- [x] **19. Limite de hashes de senha em paralelo:** o login e a recuperação limitam tentativas por endereço, mas não quantos Argon2id rodam ao mesmo tempo; limitar a concorrência (não as tentativas).
  - Pronto quando: há um limite de hashes de senha em paralelo, com teste; e a medição de memória sem swap foi repetida com ele.
- [x] **20. Limite de requisições por endereço no proxy:** um só endereço pode mandar muitos pedidos de senha ao mesmo tempo; eles esperam na fila do app e prendem threads do Tomcat. O nginx do projeto limita a taxa e as conexões simultâneas por endereço nas rotas de senha.
  - Pronto quando: as cinco rotas de senha e código respondem 429 em JSON, com `Retry-After`, ao excesso de um endereço; o resto do sistema não é limitado; e os documentos dizem que o limite vale só com o nginx do projeto.
- [x] **21. API sob `/api` no proxy:** o nginx passa a mandar ao app somente o que começa com `/api/`, tirando o prefixo, para as páginas do front não colidirem com as rotas da API (decisões em `docs/PLANO.md`, seção "Parte 21").
  - Pronto quando: toda a API responde sob `/api/` pelo proxy como antes; sem o prefixo, o nginx responde 404 e nada chega ao app; o limite da Parte 20 continua valendo.
- [x] **22. Base do front-end:** Vite, React e TypeScript em `frontend/`, fontes locais, o nginx do projeto servindo o front na mesma origem da API, CI constrói; página de prova com `/api/setup/status` (decisões em `docs/PLANO.md`, seção "Parte 22").
  - Pronto quando: `/` abre a página de prova com cabeçalhos de segurança; `/api/` funciona como antes; um arquivo que não existe em `/assets/` responde 404; a CI constrói o front e a imagem do proxy.
- [x] **23. Primeiro acesso:** o código de configuração (telas 1, 1a e 1b), com roteador, testes da tela e o código mantido só em memória; para num passo "Em construção" (decisões em `docs/PLANO.md`, seção "Parte 23").
- [x] **24. Criar administrador e código de recuperação:** telas 2 (só "começar do zero") e 3 na mesma `/setup`, com botão de mostrar senha, copiar e imprimir o código, e o módulo central da API em `src/api/` (decisões em `docs/PLANO.md`, seção "Parte 24").
- [x] **25. Login e recuperar senha:** telas 4 e 5 (decisões em `docs/PLANO.md`, seção "Parte 25").
- [x] **26. Lista de doadores (tela 6):** só leitura: barra superior com a marca e o "Sair", contagem, busca automática, tabela (cartões no celular), paginação com janela, estados de carregando, vazio, sem resultado e erro, e sessão expirada tratada. A tela provisória e o botão "Sair" dela somem aqui (decisões em `docs/PLANO.md`, seção "Parte 26").
- [ ] **27. Restaurar backup:** o lado "restaurar" da tela 2: o cartão "Restaurar um backup" ao lado de "Começar do zero" (letras A e B, duas colunas, empilhadas no celular), o subtítulo do protótipo de volta, a marca à esquerda só nesta tela, o login com aviso depois de restaurar e a consulta ao servidor quando o resultado é duvidoso. Entram junto o hover só com mouse e o visual de botão secundário desativado (decisões em `docs/PLANO.md`, seção "Parte 27").
- [ ] **28. Novo código de recuperação (backend):** rota para o administrador logado gerar outro código de recuperação (o anterior deixa de valer; pede a senha atual; exige CSRF; usa o limite de hashes em paralelo; o código novo sai uma única vez). A tela vem com a de Configurações.
  - Pronto quando: a rota tem testes (inclusive: sem login 401, sem CSRF 403, senha errada, o código antigo deixa de funcionar, o novo funciona em `/auth/recovery`), e a coleção do Postman e os documentos a descrevem.

**A numeração não é a ordem de execução:** a Parte 8 (versionamento) fica por último, depois da primeira versão utilizável.

## Antes da 1.0

- Front-end completo, com todas as funcionalidades atuais.
- Telas que ainda não têm parte: 7 (cadastro), 8 (seleção), 9 (relatório) e 10 (configurações).
- **Ainda do protótipo da tela 6, sem parte**, cada item na parte da sua tela: os botões "Exportar CSV", "Importar CSV", "Gerar lista" e "Cadastrar", as ações da linha (visualizar, editar, excluir) e o link "Configurações" na barra.

## Pendências conhecidas

- O `error_log` do nginx grava a linha do pedido com o termo da busca quando o app está fora do ar.
- Uma lista parada continua visível depois de a sessão expirar, até a próxima ação (candidato futuro: bloqueio por inatividade no front).
- O backend responde `500` para `page=2147483647&size=100` (o front nunca envia; fica para uma parte de Java).
- Teste no Windows.
- Teste na VPS com HTTPS (certificado de verdade).

## Ideias para depois da entrega (opcional)

Fora da lista de partes a entregar: só entram se sobrar vontade depois da primeira versão utilizável.

- **Auditoria (back-end, em um primeiro momento).** Deixar um rastro persistente do que aconteceu e quando, para os eventos sensíveis: login com sucesso e login que falhou; troca de senha; redefinição de senha com o código de recuperação; exportação de CSV; importação de CSV; exclusão de doador. Cadastro e edição de doador ficam de fora no começo. O sistema tem um único administrador, então o valor está em **o quê e quando**, não em quem. Perguntas em aberto para o plano:
  - O que gravar: tipo do evento, instante em UTC, resultado e um detalhe mínimo, **nunca** senha, código, CPF ou nome; para a exclusão, só o id; no login que falhou, **não** gravar o texto digitado.
  - O IP: é dado pessoal, e atrás de proxy depende de `app.trusted-proxies`.
  - A transação: o login que falhou tem de ser gravado mesmo que o resto desfaça; a exclusão, junto com a exclusão.
  - Como evitar que tentativas de login inundem a tabela, e por quanto tempo guardar.
  - Como ler: um `GET` paginado e filtrável, junto com o front. E se o backup leva a tabela.
  - Um pacote `audit` que **não referencia nenhum outro**: os outros publicam os eventos.
  - Limite honesto: quem tem acesso ao banco pode alterar o rastro (o mesmo raciocínio do `reset-admin`); a versão robusta (cadeia de hashes, gravação só de acréscimo, armazenamento separado) fica para o Trajeto Financeiro.

## Backlog (ordem a definir depois da Parte 5)

Depois da 1.0: 2FA opcional.

Sem prazo: teste da configuração do nginx de verdade no CI (hoje o CI só roda `nginx -t`; os testes de comportamento são manuais).

Sem prazo: segurança das dependências do backend, no mesmo espírito da Parte 22: `cooldown` de 3 dias no Dependabot do Maven, do Docker do backend e das actions; travar o checksum do Maven baixado pelo wrapper (`wrapper:lockdown`); avaliar uma verificação de vulnerabilidades das dependências Java no CI.

Sem prazo: tornar cada bloco da ajuda do primeiro acesso independente dos outros (hoje o segundo diz "o mesmo quadro", que depende do primeiro estar aberto).

Sem prazo: trilha de auditoria (registro das ações; detalhes em "Ideias para depois da entrega"), a decidir se antes ou depois da 1.0.

Front-end (`frontend/`, protótipos em `docs/design/`; a base é a Parte 22 e cada tela é uma parte), HTTPS e certificado automáticos (hoje só o modelo `deploy/nginx/https.conf.example`), publicar a imagem em um registro. Detalhes e armadilhas conhecidas estão em `docs/PLANO.md`. Autenticação e primeiro uso protegido por código de configuração saíram do backlog: são a Parte 7 (regras e testes em `docs/PLANO.md`).

O nome aceita espaços Unicode, que o `\S` não conta como espaço: um nome com U+00A0 nas pontas, ou feito só de espaços invisíveis (por exemplo dois U+00A0), passa na validação. Decidir a regra depois. Relacionado: uma quebra de linha no meio do nome é recusada com a mensagem de espaço nas pontas.

Extrair um repositório template (base Spring Boot) depois da Parte 8.

CI e repositório: incluir o job `docker-image` nos checks exigidos pelo ruleset, se quisermos que ele bloqueie o merge. As notificações no Discord já funcionam por webhook do GitHub (nada a fazer).

Limites de log que sobraram da Parte 15 (detalhes em `docs/PLANO.md`, "Logs sem dados pessoais"): o `error_log` do nginx cita a requisição com a query nos erros do próprio proxy; algumas mensagens curtas de erro do PostgreSQL citam um valor; o `?search=` fica no histórico do navegador; mudar a busca para `POST` é uma decisão de API ainda em aberto.
