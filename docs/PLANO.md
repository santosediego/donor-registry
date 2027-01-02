# Registro de Doadores: plano de desenvolvimento

Documento de trabalho para o desenvolvimento do projeto, pensado para ser usado como briefing ao delegar código à IA. Cada parte tem objetivo, o que muda e como saber que ficou certo.

> **Sobre as rotas citadas aqui:** são as do app (sem prefixo). Desde a Parte 21, pelo proxy a API fica sob `/api` (`/auth/login` é chamada como `/api/auth/login`). As decisões e os testes das partes anteriores ficam como foram escritos.

## 1. Contexto

- O Registro de Doadores é uma releitura, atualização e melhoria de um projeto antigo, feito pelo autor para uma ONG. O objetivo deste repositório é **aprender e praticar a delegação do desenvolvimento para a IA** (Claude e Claude Code), em vez de desenvolver sozinho.
- O sistema original foi pensado para rodar localmente na máquina do cliente, e o CSV existia para levar dados de uma instalação para outra. O projeto novo continua podendo rodar assim, mas também **precisa rodar hospedado** (servidor ou nuvem). Não há suporte a sistemas já descontinuados (Windows 7, por exemplo): quem estiver neles hospeda o sistema em outro lugar.
- **Stack do projeto novo:** Spring Boot 4.1.2 (gerado pelo Spring Initializr; `groupId` `com.santosediego`, `artifactId` `donor-registry`), Java 25 (LTS), JPA/Hibernate, Liquibase, PostgreSQL (uso real; H2 em memória só nos testes), React com Vite e TypeScript no front (`frontend/`).
- **Repositório novo, público, começando do zero.** O código antigo não é usado. As regras de negócio e os problemas que o projeto antigo teve estão resumidos na seção 5, e cada problema vira um teste no projeto novo.

## 2. Decisões já tomadas

| Tema | Decisão |
|------|---------|
| Tipo de aplicação | Roda local **ou hospedado**, o mesmo sistema nos dois casos (nenhuma tela ou texto preso a "este computador") |
| Login | Mantido, com **um único administrador** (sem CRUD de usuários nem papéis). **Sessão com cookie** (ver seção 4, Autenticação). ~~JWT ou sessão: decidir na etapa de autenticação~~ (substituído) |
| Senha padrão | Não existe: o primeiro uso pede a senha do administrador |
| Recuperação | Código de recuperação (formato a decidir na etapa de autenticação), mostrado uma única vez; se perder também o código, comando de **redefinição do administrador** rodado no terminal do servidor |
| Contato, nome da entidade e logo | Viram **configuração** (tabela e tela), saem do código |
| Esquema do banco | **Liquibase** (YAML), no lugar do `create.sql` gerado à mão. Até a tag `v0.1.0` os changeSets já aplicados podiam ser editados e o banco de dev recriado; desde ela, nunca se edita, cria-se um novo |
| Exportação | **CSV e backup**, com papéis diferentes (ver seção 6) |
| Primeiro uso | Protegido por um **código de configuração** gerado pelo back na primeira inicialização; sem ele não se cria o administrador nem se restaura backup (ver seção 4, Autenticação) |
| Distribuição | **Docker** (`compose` com banco, back e front) e um README de "como rodar" são o essencial. O **script de instalação** é opcional, fica para o fim |
| Layout | Protótipos novos em `docs/design/` (lista, cadastro, seleção, relatório, login, primeiro uso, recuperação e configurações) |
| Banco | **PostgreSQL** para uso real (local ou hospedado). **H2 em memória** só nos testes automatizados e na demonstração (os dados não persistem) |
| Ferramentas | Java LTS (25), Spring Boot na versão estável mais recente (4.1.x), Node LTS no front. Tudo atual e mantido; sem versões descontinuadas |
| Idioma | Conversa e documentação em português (pt-BR). **Código, branches e commits em inglês** (nomes de classe, tabela e coluna incluídos) |
| Versionamento | SemVer automatizado com release-please a partir de Conventional Commits (`feat` = minor, `fix` = patch; `docs`, `test`, `refactor`, `chore`, `build` e `ci` não mudam a versão). Detalhes na seção "Versionamento (Parte 8)" |
| Testes | Padrão AAA (*arrange, act, assert*). O autor escreve os cenários, a IA implementa, e o autor prova que cada teste falha quando o código é quebrado de propósito |

## 3. Como delegar à IA

Combinados entre o autor e a IA:

1. **Uma parte por vez.** Fazer só a parte pedida, sem antecipar as seguintes. Ao terminar, abrir o PR e parar.
2. **Prompt autocontido.** A IA que escreve o código (Claude Code) não vê as conversas nem os projetos antigos do autor. Tudo que ela precisa está no prompt, no `CLAUDE.md`, no `docs/ROADMAP.md` e neste plano.
3. **Plano antes do código.** A IA apresenta o plano (classes, decisões, dúvidas) e espera a aprovação do autor antes de escrever.
4. **Testes automatizados na Parte 5.** O autor escreve os cenários em linguagem de QA, a IA implementa em AAA, e o autor prova que cada teste falha quando o código é quebrado. Até lá, o autor valida cada parte à mão (Postman, banco, logs).
5. **Commits pequenos**, com um propósito cada. Se a IA errar, faz-se um commit novo (sem `--amend` nem *force push*).
6. **Convenções desde o início:** monorepo (`backend/`, `frontend/`), perfis de `properties` (test, dev, prod), Liquibase, sem segredo no repositório.
7. **Revisão pelo autor.** O autor lê cada diff como se fosse PR de outra pessoa e pergunta "por que assim?" onde não entender; a IA explica antes de seguir.
8. Não misturar atualização de dependências com mudança de funcionalidade.
9. **Fluxo de git:**
   - `main`: produção, protegida (só entra por *pull request*, vindo da `dev`; a exceção é o PR de release, ver "Versionamento (Parte 8)").
   - `dev`: integração e testes exploratórios. Roda com o perfil `dev` e um banco real, separado do de produção. Também protegida.
   - **Branches curtas por parte** saem da `dev` e voltam para ela por PR: `ia/part-NN-descricao` (trabalho da IA) e `diego/...` (trabalho do autor). Apagadas após o merge.
   - Quando a `dev` estiver validada nos testes exploratórios, PR da `dev` para a `main`.
   - Quem **aprova e faz o merge é o autor** ("Create a merge commit", o único tipo de merge do projeto, apagando a descrição do merge commit), depois de ler o diff, fazer a própria validação e ver os testes passando (GitHub Actions, a partir da Parte 6).
   - **Título do PR em Conventional Commits, em inglês** (`feat(donor): ...`); o número da parte vai na descrição.
   - Commits da IA levam `Co-Authored-By`, o que deixa claro no repositório público o que foi feito com ela.

## 4. Trilha e backlog

A ordem, o status e o critério de "pronto" de cada parte ficam em `docs/ROADMAP.md`. Aqui ficam os detalhes que não cabem lá.

### Trilha de fundação (resumo)

0. Preparar o repositório. 1. Esqueleto Spring Boot. 2. Configuração (Liquibase, perfis, `.env`). 3. Modelo: `Donor` (3.1), `Address` (3.2), dados de exemplo (3.3). 4. CRUD de doador: criar e buscar por id (4.1), listagem paginada com filtro (4.2), atualizar e excluir (4.3). 5. Testes AAA. 6. CI (GitHub Actions). 7. Autenticação (7.1 a 7.5). 8. Versionamento (release-please).

### Parte 5: testes (como fazer)

- O autor escreve os cenários (visão de QA): cadastrar, buscar, paginar, editar, excluir, e os casos de erro. Cada item da seção 5 (armadilhas) é candidato a cenário.
- A IA implementa cada cenário em AAA (service com Mockito, repositório, MockMvc e integração, conforme fizer sentido).
- O autor quebra o código de propósito e confere que o teste correspondente falha. Teste que nunca falha não prova nada.

## Backlog detalhado

A ordem do backlog é definida depois da Parte 5. Cada tema abaixo vira uma ou mais partes no ROADMAP quando chegar a vez.

### Autenticação (sessão com cookie; ~~proposta com JWT; JWT ou sessão ainda a decidir~~ substituído)
- **Decisão: sessão com cookie, não JWT.** Login com usuário e senha. Sem OAuth2 e sem `client-id`/`client-secret`.
  - ~~**Autenticação com JWT:** token assinado e validado por um filtro do Spring Security; algoritmo de assinatura e duração do token definidos nesta etapa.~~ Substituído pela sessão.
- **Um único usuário (administrador).** Não há cadastro de usuários nem níveis de acesso. "Acessos" significa: logado entra, não logado recebe 401.
- **Limitação consciente:** com um administrador só, uma conta compartilhada não registra quem fez o quê.
- **Sessões em memória:** reiniciar o servidor desloga todos. Aceitável.
- **Pacote próprio (`auth`), com subpacotes por camada:** autenticação, 2FA, recuperação e configurações não dependem das classes de doador (`Donor`, `Address`...). O motivo é a coesão e o isolamento do domínio de autenticação; o módulo não é feito para ser reaproveitado em outros projetos.
- **Topologia (decidida na Parte 7.3): mesma origem.** Um proxy reverso serve o front em `/` e a API em `/api`, tirando o `/api` antes de repassar (o código não tem prefixo; feito no nginx na Parte 21, ver a seção "Parte 21"). Em desenvolvimento, o proxy do Vite faz o mesmo. **Sem CORS.** Subdomínios e domínios separados não são suportados: são outra origem para o navegador, que exigiria CORS (e, em domínios separados, o cookie de sessão nem seria enviado).
- **Contrato do login (Parte 7.3):**
  - `POST /auth/login` (corpo `{"username","password"}`): 204 com `Set-Cookie`. Usuário ou senha errados, campo ausente, nulo, vazio ou grande demais, e sistema ainda sem administrador: o mesmo **401** "Usuário ou senha incorretos.", e conta tentativa. JSON ilegível ou sem corpo: 400 (415 e 405 para tipo e método), sem contar. Bloqueado: **429** com `Retry-After`. Sem vaga para verificar a senha: **503** com `Retry-After`, sem contar (ver "Parte 19"); vale também para a troca de senha, a recuperação e a criação do administrador.
  - `POST /auth/logout`: sempre 204, com ou sem sessão; invalida a sessão no servidor.
  - O usuário é normalizado (`UsernamePolicy`); a senha só passa pela normalização NFC. Usuário inexistente confere a senha contra um hash falso, para o tempo não revelar a diferença.
- **Limite do login (Parte 7.3):** só **por endereço de origem**, porque com uma conta só um limite por conta ou global deixaria um estranho trancar o administrador. 5 erros bloqueiam por 1 minuto, dobrando até 15; login certo zera o endereço; tentativa durante o bloqueio não conta nem estende; IPv6 é agrupado por /64. Em memória, com teto de 10.000 endereços: endereço bloqueado nunca é descartado, e com o teto cheio de bloqueados um endereço novo é conferido sem ser contado. **Limitações conscientes:** quem divide o endereço com o atacante espera o bloqueio; ataque de muitos endereços não tem teto total (a senha mínima de 15 caracteres é a defesa).
  - Atrás do proxy, `APP_TRUSTED_PROXIES` diz de quem aceitar `X-Forwarded-For`; sem ela o cabeçalho é ignorado. Mal configurada, todos parecem o mesmo endereço (o limite vira global) ou o atacante forja o seu.
- **Sessão (Parte 7.3):** no servidor, em memória. Expira com 30 minutos de inatividade ou 8 horas desde o login. O login sempre cria uma sessão nova (contra fixação). Várias sessões ao mesmo tempo são permitidas.
- **Cookie (Parte 7.3):** `donor_registry_session`, `HttpOnly`, `SameSite=Strict`, `Path=/`, `Secure` por padrão (desligado só em `dev` e `test`, que usam HTTP local).
- **Sem endpoint do usuário logado:** a API não tem rota para consultar quem está logado, e o front **não mostra nome nem rótulo de perfil** (nem a palavra "Admin"), só o botão "Sair". O protótipo em `docs/design` mostra "Admin" e será ajustado na parte do front.
- **Proteção das rotas (Parte 7.4):** nega por padrão (`anyRequest().authenticated()`). Públicas, por caminho e qualquer método (método errado continua 405): `/setup/status`, `/setup/code/verify`, `/setup/admin`, `/auth/login`, `/auth/logout` `/auth/recovery` (desde a Parte 7.5b) e `/setup/restore` (desde a Parte 13), sete no total. O resto exige login; sem login recebe **401** no formato `StandardError` ("Autenticação necessária."), a mesma resposta para sem cookie, cookie inválido, sessão vencida e encerrada, sem `WWW-Authenticate` e sem redirecionamento. Rota inexistente sem login também recebe 401 (o 404 só aparece depois do login). O erro sai do `ResourceExceptionHandler` (o `EntryPoint` só repassa a exceção). O teste `RouteInventoryTest` lista as rotas registradas e quebra se uma rota nova ficar fora da lista pública sem dar 401.
- **CSRF (Parte 7.4):** token no cookie `XSRF-TOKEN` (legível pelo JavaScript, `SameSite=Strict`, `Secure` como o da sessão), devolvido no cabeçalho `X-XSRF-TOKEN` em POST, PUT, PATCH e DELETE (GET nunca). É *double submit*: o servidor compara cabeçalho e cookie, o token não pertence a uma sessão. O cookie sai em toda resposta a um GET (o front chama `GET /setup/status` ao abrir). As seis rotas públicas (cinco até a Parte 7.5b) ficam fora do CSRF (são chamadas sem sessão); lista fixa, conferida por teste. Sem token, recebe **403** `StandardError` (inclusive sem login).
- **Cabeçalhos (Parte 7.4):** `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'` e `Cache-Control: no-store` em **toda** resposta da API (CPF e tipo sanguíneo não podem ficar em cache). `Strict-Transport-Security` só em HTTPS (o proxy com HTTPS é quem garante em produção). Não há exceção: o console do H2, que tinha cabeçalhos próprios no perfil `test`, foi removido na Parte 16b.
- **Firewall do Spring Security (diferença conhecida, decidida na Parte 7.3):** URLs com `;`, `//`, `..` ou `%25` e métodos incomuns (como `PROPFIND`) recebem **400 antes do controller**. O corpo desse 400 não tem o formato do projeto (não traz `message`). Nenhum cliente normal envia essas URLs, e o firewall protege as regras de rota da Parte 7.4 contra truques de caminho. Não afrouxar.
- **Alterar senha (Parte 7.5a):** `POST /auth/password` (corpo `{"currentPassword","newPassword"}`), rota protegida e com CSRF (401 sem login, 403 sem token).
  - Sucesso: **204** sem corpo, com o cookie da sessão renovada. Senha atual errada, ausente, nula ou vazia: **400** `ValidationError` com `errors` no campo `currentPassword` ("Senha atual incorreta."), e conta tentativa. **Não é 401**: numa rota protegida o front lê 401 como "sessão vencida" e voltaria ao login. Bloqueado: **429** com `Retry-After`. JSON ilegível: 400, sem contar.
  - Ordem: a senha atual é conferida primeiro e sozinha; só depois valem as regras da nova (400 com `errors` no campo `newPassword`). A senha nova segue o mesmo `PasswordPolicy` do primeiro uso (com o usuário da conta) e precisa ser **diferente da atual**. A comparação é entre os dois textos do pedido, normalizados (NFC): a atual acabou de ser conferida contra o hash, então é a senha guardada e não é preciso outro Argon2.
  - Log: só "Password changed (account id=N)."; nenhuma senha, hash ou usuário.
- **Limite da troca de senha (Parte 7.5a):** **por conta** (o id vem da sessão), num `PasswordChangeAttemptLimiter` próprio, separado do limite do login (os contadores não se misturam). 5 erros bloqueiam por 1 minuto, dobrando até 15; durante o bloqueio, até a senha certa é recusada; senha atual certa zera. Por endereço seria contornável (a sessão roubada funciona de qualquer endereço). **Limitação consciente:** quem roubou a sessão pode bloquear a troca de senha do administrador por até 15 minutos; com a sessão ele já poderia fazer pior.
- **Sessões depois de uma troca de senha (Parte 7.5a; a 7.5b e a 7.5c dependem desta regra):** no login, a sessão guarda o id da conta e um **carimbo**: o SHA-256 do hash da senha (nunca a senha nem o hash). A cada pedido, um filtro logo depois do de expiração busca a conta **pelo id guardado com o carimbo** (sem depender do contexto de segurança e sem criar sessão) e compara o carimbo com o do hash atual (`MessageDigest.isEqual`). Diferente, ou conta inexistente: a sessão é invalidada e o pedido recebe o 401 de sempre. Como o Argon2 usa sal aleatório, **qualquer** troca de hash encerra as sessões antigas, também quando feita por outro processo no mesmo banco (o comando de terminal da 7.5c): basta trocar o hash. Custo: uma consulta pela chave primária por pedido com sessão, sem cache (um cache não veria a troca feita por outro processo).
  - **A sessão de quem trocou continua**, com o **id renovado** (contra fixação) e um carimbo novo.
  - **Sessão sem carimbo é ignorada (decisão consciente).** Todo login real grava o carimbo; uma sessão autenticada sem carimbo só existe na autenticação simulada dos testes (`LoggedInAdministrator`, que monta o `Authentication` sem passar pelo login). Exigir o carimbo derrubaria esses testes sem proteger nada a mais. É a mesma regra do `expireOrRenew` para a sessão sem horários.
  - Alternativa descartada: um registro em memória das sessões de cada conta. Não alcançaria a troca feita pelo comando de terminal, que roda em outro processo.
- **Primeiro uso:** criar o administrador (usuário e senha escolhidos) **ou** restaurar um backup.
- ~~**Segredo do JWT gerado na primeira execução**, guardado em arquivo local (fora do repositório e fora do backup).~~ Substituído pela decisão de sessão: não existe segredo de JWT.
- **Código de recuperação** gerado no primeiro uso, mostrado uma vez e guardado só como hash (decidido na Parte 7.5b, abaixo).
- Tela de redefinir senha pelo código e "Alterar senha" nas configurações.
- ~~**Código de recuperação: formato a decidir quando chegarmos nesta etapa**~~ Decidido na Parte 7.5b:
- **Código de recuperação (Parte 7.5b):**
  - **Formato:** Base32 Crockford, 16 caracteres sorteados com `SecureRandom` (80 bits), mostrados como `XXXX-XXXX-XXXX-XXXX`. Alfabeto `0123456789ABCDEFGHJKMNPQRSTVWXYZ` (sem I, L, O e U). **Sem dígito verificador**: a normalização já absorve as trocas comuns e o limite de tentativas tolera um erro de digitação; o símbolo de verificação do Crockford (`* ~ $ = U`) é ruim de ler e digitar. Gerador próprio (`RecoveryCodeGenerator`), separado do código de configuração: alfabeto, tamanho e normalização diferentes.
  - **Entrada:** ignora maiúsculas e minúsculas, hífen e espaços (inclusive tabulação e espaço não separável); lê `O` como `0` e `I`/`L` como `1`. Qualquer outro caractere fora do alfabeto (`U`, acento, símbolo) torna o código **impossível**: nada é removido nem convertido em silêncio. O resultado precisa ter exatamente 16 caracteres.
  - **Guardado:** só o hash Argon2id (`PasswordHasher`) dos 16 caracteres normalizados, na coluna `recovery_code_hash` (changeSet `003`). Nunca é comparado como texto. Criado junto com o administrador, no mesmo INSERT.
  - **A coluna aceita nulo:** com `NOT NULL`, os oito arquivos de teste que criam conta pelo `UserAccountFactory` teriam de fornecer um hash de código. Administrador sem código (o criado antes da Parte 7.5b) recebe a mesma resposta de código inválido; o caminho dele é o comando de redefinição do administrador (7.5c).
  - **Redefinir:** `POST /auth/recovery` (corpo `{"recoveryCode","newPassword"}`), **pública e fora do CSRF**, como o login (chamada sem sessão; o que a protege é o código no corpo). Sucesso: **200** `{"recoveryCode":"XXXX-XXXX-XXXX-XXXX"}`, o código **novo**, mostrado uma vez; o usado deixa de valer. Não faz login nem cria cookie.
  - Código errado, mal formado, vazio, nulo ou ausente, sistema sem administrador, administrador sem código, e o perdedor de uma corrida: a mesma **403** `StandardError` "Código de recuperação inválido.". **Não é 401:** o front lê 401 como "faça login". Toda tentativa contada faz exatamente um Argon2 (contra um hash falso quando não há código com que comparar), para o tempo de resposta não separar os casos. JSON ilegível: 400, sem contar.
  - **Ordem:** o código é conferido primeiro e sozinho; só depois vale o `PasswordPolicy` da senha nova (com o usuário da conta). Senha nova reprovada: **400** `ValidationError` no campo `newPassword`, e o código **não** é consumido. A senha nova pode ser igual à antiga (o dono a esqueceu; comparar custaria outro Argon2).
  - **Atomicidade e corrida:** a senha nova e o hash do código novo são gravados por **um único UPDATE condicional** (`... WHERE id = :id AND recovery_code_hash = :hashConferido`). Ou grava as duas colunas ou nenhuma; de dois pedidos com o mesmo código, o segundo não encontra a linha e recebe o 403. Alternativa descartada: `@Version` (mais uma coluna, e valeria para toda gravação da conta).
  - **Resposta perdida no caminho:** o código usado já não vale e o novo não foi visto. O administrador sabe a senha nova e entra, mas fica sem código: o caminho é a 7.5c. Não há rota para gerar outro código logado (fora da 7.5b).
  - **Sessões:** a redefinição troca o hash da senha, então o carimbo das sessões abertas deixa de bater e elas morrem no pedido seguinte (regra da 7.5a). Nada mudou em `LoginSessions`.
  - **Log:** só "Password reset with the recovery code (account id=N)." e, no bloqueio, "Recovery code blocked for address ... for N minutes."; nenhum código, senha, hash ou usuário.
- **Limite do código de recuperação (Parte 7.5b):** **por endereço**, com os números do login (5 erros bloqueiam por 1 minuto, dobrando até 15; IPv6 por /64; teto de 10.000 endereços), num `RecoveryAttemptLimiter` próprio: os contadores do login e da recuperação não se misturam. Durante o bloqueio, até o código certo é recusado (**429** com `Retry-After`). Global foi descartado pela razão do login: com uma conta só, um estranho trancaria a recuperação do administrador. Com 80 bits, o limite protege sobretudo a CPU e a memória (cada tentativa é um Argon2).
  - A contagem por endereço foi extraída do `LoginAttemptLimiter` para o `AddressAttemptLimiter` (commit `refactor(auth)` próprio). Cada limitador tem a sua instância; o do login manteve regras, constantes, exceções e texto do log.
- **Caminhos de recuperação:**
  1. Lembra a senha: Configurações > Alterar senha.
  2. Esqueceu a senha, tem o código: tela "Recuperar senha". Se o 2FA estiver ligado, o código também o desliga (é a recuperação do 2FA, não há segundo mecanismo). Depois de usado, o código é substituído por um novo, mostrado uma vez.
  3. Perdeu a senha **e** o código: comando de **redefinição do administrador**, rodado no terminal por quem administra o servidor (`redefinir-admin`, ou `docker exec ...` no Docker). Define nova senha (pedida no prompt, **nunca como argumento** do comando), desliga o 2FA e gera novo código; **os doadores e as configurações não são apagados**. Regras: **nunca** existe como endpoint HTTP nem como botão no sistema; registra o evento no log; tem teste automatizado (senha trocada, 2FA desligado, dados intactos). Não enfraquece a segurança: quem tem acesso ao servidor já tem acesso ao banco e aos segredos.
     - **Nota da Parte 7.5c:** o 2FA ainda não existe, então o comando **não** mexe em 2FA nenhum. A parte "desliga o 2FA" só passa a valer se o 2FA for feito (nesse caso, o comando ganha esse passo e o teste correspondente). Detalhes do que foi feito em "Comando de redefinição do administrador (Parte 7.5c)", abaixo.
  - Restaurar um backup não troca a senha: o backup restaura o que estava lá, e a redefinição acima cobre o caso de senha perdida.
- **Comando de redefinição do administrador (Parte 7.5c):**
  - **Como é chamado:** a mesma aplicação com um argumento: `java -jar donor-registry-<versão>.jar reset-admin` (nome em inglês no código; o `redefinir-admin` citado acima era o nome provisório). No `main`, o argumento `reset-admin` sobe o Spring **sem servidor web**, executa e sai com código 0 (feito) ou 1 (nada mudou). Qualquer outro argumento é recusado antes de subir a aplicação. Sem Docker, também serve `./mvnw spring-boot:run -Dspring-boot.run.arguments=reset-admin`, mas o Maven mistura a saída dele com a do comando. **Docker (previsto, ainda não testado, depende da etapa de Docker):** `docker compose run --rm -it <serviço> reset-admin` (contêiner novo só para o comando, mesmo banco e variáveis, sem disputar porta) ou `docker compose exec -it <serviço> java -jar <jar> reset-admin` (segunda JVM dentro do contêiner do servidor). Recomendado: `run --rm`. Os dois precisam do `-it`; validar esses comandos faz parte da etapa de Docker.
  - **Nunca é endpoint nem botão:** o `AdminResetCommand` só existe como bean em contexto **sem web** e com um `AdminTerminal` entregue pelo `main`; num servidor web ele não existe (teste `AdminResetConfigTest`), e o `RouteInventoryTest` segue sem rota nova.
  - **A senha:** só pelo terminal, **sem eco** (`System.console().readPassword`), digitada **duas vezes**; nunca como argumento nem por entrada redirecionada. Sem terminal interativo (`System.console()` nulo ou `isTerminal()` falso, como `docker exec` sem `-it` ou um pipe): **recusa com mensagem clara**, sem tocar no banco (ler da entrada padrão a deixaria vazar para pipes e histórico, o mesmo problema do argumento). Os `char[]` são zerados depois de usados. A senha passa pelo **mesmo** `PasswordPolicy` (com o usuário da conta) e pelo mesmo `PasswordHasher` (NFC e Argon2id) do primeiro uso e do alterar senha: não há caminho paralelo. Uma tentativa por execução: reprovada, o comando sai e roda-se de novo.
  - **O que faz, em ordem:** confere o terminal; busca o administrador (**recusa se não houver**: não cria conta, não cria `setup-code.txt` nem o quadro com o código de configuração, porque o `main` desliga `app.setup-code.initialize-on-startup`); lê e confere a senha; aplica a política; gera o código novo como na 7.5b; grava o hash da senha e o hash do código novo num **único `saveAndFlush`** (as duas colunas ou nenhuma); **só depois** registra no log `Administrator reset (account id=N).` e mostra o código **uma vez, no terminal** (nunca no log). Se a gravação falhar: nada muda, o código não é mostrado, sai com 1; o log traz só o tipo da exceção (a mensagem de um erro de banco poderia citar valores da linha). Se o commit passar e a escrita no terminal falhar, o código se perde e roda-se o comando de novo.
  - **O que não faz:** não apaga doador nem configuração (o pacote `auth` nem enxerga `Donor`), não pede a senha antiga ou o código antigo, não abre rota, não zera os limitadores de tentativas (ficam na memória do servidor).
  - **Sessões de um servidor ligado:** a regra da 7.5a **cobre** este caso: o comando troca o hash da senha, o carimbo das sessões abertas deixa de bater e cada uma morre **no pedido seguinte** (401 de sempre), mesmo o comando sendo outro processo. **Não é preciso parar o servidor.** Bloqueio residual: um bloqueio do limite do login que já estava ativo no servidor continua (até 15 minutos), porque o comando não alcança a memória dele; reiniciar o servidor também o zera.
  - **Concorrência:** usa `save` simples (um operador, um administrador); não há UPDATE condicional como na recuperação pelo código.
  - **Apresentação:** o comando silencia o log de inicialização (nível `WARN` na raiz; `INFO` só para o pacote do projeto) e o banner, para o código aparecer sozinho no fim da saída, não enterrado entre linhas do Spring.
  - **Fora do teste automático:** o terminal real (eco desligado e a detecção de terminal interativo). Conferido à mão. Um mutante em `ConsoleAdminTerminal.isInteractive` (`console != null` sem `isTerminal()`) sobrevive aos testes por isso.
- **Primeiro uso protegido: código de configuração.**
  - **Problema:** numa instalação recém-subida e exposta na rede, a tela de primeiro uso (criar o administrador ou restaurar um backup) ficaria aberta a quem chegasse primeiro.
  - **Divisão:** a Parte 7.2a faz o código de configuração e o limite de tentativas, sem endpoint; a 7.2b faz os endpoints de primeiro uso, a criação do administrador, o fechamento e o teste de corrida.
  - **Solução:** na primeira inicialização, sem nenhum administrador no banco, o back gera um **código de configuração** de 8 caracteres no formato `XXXX-XXXX`: letras e números sem caracteres ambíguos (sem 0/O, 1/I/L), sorteado com `SecureRandom` (cerca de 40 bits). A comparação ignora maiúsculas, minúsculas, hífen e espaço, e é feita em tempo constante. Quem consegue ler o log ou a pasta de dados está de fato na instalação.
  - **Onde aparece:** em um quadro no log, a cada inicialização enquanto não há administrador (`docker compose logs` no Docker; a saída do programa quando roda sem Docker) e gravado em `setup-code.txt`, na pasta de dados (legível só pelo dono). O arquivo é apagado quando o administrador é criado. O caminho da pasta de dados é a propriedade `app.data-dir` (variável `APP_DATA_DIR`; padrão `data`, relativo à pasta de onde a aplicação roda); o valor usado no Docker será definido na etapa de Docker.
  - **Escolher o código:** variável `SETUP_CODE` no `.env`, com o mesmo formato e tamanho (8 caracteres); se for inválida, a aplicação não sobe. O quadro do log avisa que está usando o código definido e não o mostra. Esse código **não muda** no reinício.
  - **Validade:** sem prazo. Enquanto não há administrador, o código gerado é **reaproveitado** do `setup-code.txt` no reinício: reiniciar no meio da configuração não invalida o código já copiado.
  - **Regras de segurança (cada uma vira teste):**
    1. Vale para os dois caminhos do primeiro uso: criar o administrador **e** restaurar backup. É exigido **na API**, não só na tela: o front guarda o código apenas na memória e o reenvia, e o servidor o confere em cada requisição.
    2. Limite de tentativas com **um contador único**, compartilhado por todos os endpoints do primeiro uso e **global** (não por IP: atrás de proxy o IP é o do proxy). 5 tentativas; depois, bloqueio de 5 minutos, que dobra a cada novo bloqueio até 1 hora. O contador fica em memória: reiniciar o sistema o zera. **Limitação consciente:** por o contador ser global (sem IP, por escolha), qualquer pessoa que alcance o endereço consegue bloquear a configuração por até 1 hora.
    3. Reiniciar antes de concluir: o código continua o mesmo (o gerado é lido do `setup-code.txt`; o definido em `SETUP_CODE` permanece), e o reinício só zera o contador.
    4. Só pode existir um administrador, mesmo com requisições simultâneas (restrição no banco).
    5. Depois que o administrador existe, os endpoints de primeiro uso respondem 404 para sempre, o arquivo é apagado e o código nunca mais aparece em log.
    6. O código não é registrado em log depois de usado, nem o digitado errado.
    7. Testes obrigatórios: sem código não cria administrador; código errado não cria; bloqueio após as tentativas (e contador único entre os endpoints); endpoint fechado depois do primeiro administrador; restaurar backup também exige o código; dois "criar administrador" simultâneos geram um só; `SETUP_CODE` inválido impede a aplicação de subir.
  - **Contrato da API (decidido na Parte 7.2b):**
    - `GET /setup/status` devolve 200 com `{"setupRequired": true|false}` (só consulta o banco; não conta tentativa). É a **única exceção** ao "404 para sempre": o front precisa dela para escolher entre a tela de configuração e o login. Ela revela apenas se o sistema ainda não tem administrador, algo que a própria tela de login já mostra. Desde a Parte 13 devolve também `canRestore` (ver "Backup criptografado (Parte 13)"): `{"setupRequired": true|false, "canRestore": true|false}`. Mudança só aditiva.
    - `POST /setup/code/verify` (corpo `{"setupCode"}`) confere o código e não cria nada: 204 se certo.
    - `POST /setup/admin` (corpo `{"setupCode","username","password"}`) devolve 201 com `{"id"}` (sem usuário, senha nem hash; sem cookie, porque criar não faz login). **Mudou na Parte 7.5b:** devolve 201 com `{"id","recoveryCode"}`, o código de recuperação mostrado uma única vez (a resposta sai com `no-store`, como toda resposta da API).
    - Código errado, ausente ou vazio (JSON válido): **403** com `attemptsLeft` (de 4 a 1). Bloqueado: **429** com `Retry-After` em segundos e mensagem em minutos; durante o bloqueio, até o código certo é recusado. Já há administrador, ou nenhum código carregado: **404**, a mesma resposta para os dois casos, sem contar tentativa e sem log. JSON ilegível, sem corpo ou de outro tipo: 400 (ou 415 e 405) e **não conta** tentativa, porque nenhum palpite foi conferido.
    - Ordem no `admin`: o código é conferido **primeiro** e sozinho; só depois valem as regras de usuário e senha (400 com `errors` por campo `username`/`password`). Código certo com dados reprovados não conta como erro e não consome o código.
    - Corrida: dois pedidos simultâneos podem passar pela checagem "há administrador?"; a restrição `singleton` do banco deixa passar um só, e o perdedor recebe o mesmo 404 do sistema já configurado, sem expor valores do banco.
    - Depois de criar: o verificador esquece o código, o `setup-code.txt` é apagado (se falhar, o administrador continua criado e o log avisa só o caminho) e o log registra apenas "Administrator created (id=N)".
  - **Não confundir três coisas:** o **código de configuração** (do servidor, uso único na instalação), o **código de recuperação** (do usuário, mostrado uma vez ao criar o administrador) e o **comando de redefinição do administrador** (terminal do servidor). Restaurar backup pelo primeiro uso exige o código de configuração; restaurar logado, em Configurações, é outro endpoint, autenticado.
  - **Fluxo:** sistema sem administrador abre na tela 1; código correto leva à tela 2 (selo "Código de configuração confirmado"); criar o administrador leva à tela 3; depois, a lista. Com administrador já existente o sistema abre no Login, e a tela 1 deixa de existir.
  - **Alternativa registrada, não adotada agora:** criar o administrador por variáveis de ambiente, pulando a tela de primeiro uso, como fazem alguns serviços hospedados por conta própria.
- **Limite de tentativas** no login, na troca de senha e no código de recuperação (atraso progressivo ou bloqueio temporário). **HTTPS** obrigatório quando hospedado (proxy reverso).
- Sem valor padrão para segredo em nenhum perfil: se faltar, a aplicação falha ao subir.

### Segundo fator de autenticação (TOTP, opcional)

Opcional para quem usa: **desligado por padrão**, ativado em Configurações. Só depois de o resto estar de pé.

- **Padrão:** TOTP (RFC 6238), o código de 6 dígitos de qualquer app autenticador. Sem SMS nem e-mail, sem serviço externo, funciona offline.
- **Biblioteca:** usar uma biblioteca de TOTP mantida e de licença permissiva (Apache 2.0 ou MIT), em vez de escrever o algoritmo; mais uma lib pequena para o QR code. Janela de tolerância de 30 s para cada lado, por causa do relógio.
- **Ativar:** gerar o segredo, mostrar QR e texto, e só ligar depois de o usuário digitar um código válido.
- **Segredo cifrado no banco** (não pode ser hash, o servidor precisa dele), com chave gerada na instalação e **incluído no backup** (que já é cifrado), para a restauração não trancar o administrador.
- **Login:** senha primeiro, depois o código; limite de tentativas também no segundo passo.
- **Perdeu o celular:** código de recuperação ou comando de redefinição do administrador; ambos desligam o 2FA. Como o código passa a valer pelos dois fatores, precisa ser tratado como a chave mestra: aparece uma vez, hash no banco, limite de tentativas.
- **Isolamento:** manter autenticação, 2FA, código de recuperação, backup e configurações num pacote próprio, sem depender das classes de doador (`Donor`, `Address`...), por coesão e isolamento do domínio. Basta separar por pacote.


### Configurações da entidade
- Tabela de configurações (nome da entidade, contato, logo), API protegida e tela.
- Relatório lê desses dados. Nenhum logo, telefone ou nome real no código-fonte.
- **Dados (Parte 9a):** o "contato" virou **telefone** e **e-mail**, um de cada. Mais de um número é decisão futura (outro campo ou uma lista).
  - **Pacote `settings`**, com subpacotes por camada. Não referencia nada fora dele (`SettingsPackageIndependenceTest`).
  - **Tabela `tb_entity_settings`, linha única** (changeSet `004`, em todos os perfis), com o mesmo truque da coluna `singleton` da `tb_user_account`. A própria migração cria a linha, **vazia**: nulo quer dizer "ainda não configurado". Se a linha for apagada no banco, a API devolve 500, o log explica como recriá-la e o sistema **não** a recria sozinho, para a perda não passar despercebida.
  - **Rotas, as duas protegidas:** `GET /settings` e `PUT /settings` (com CSRF). As duas devolvem `name`, `phone`, `email` e `updatedAt`, sem `id`. O `PUT` substitui tudo: `phone` ou `email` ausente ou nulo apaga o campo. `PUT` idêntico não muda `updatedAt`. Campo desconhecido no corpo é ignorado.
  - **Validação:** as pontas são aparadas antes de validar e de gravar (espaços Unicode, inclusive o não separável, tabulação e quebra de linha). `name` obrigatório, 1 a 120 caracteres, sem caractere de controle no meio. `phone` opcional, 10 ou 11 dígitos. `email` opcional, até 120, no formato `algo@algo.algo`, sem espaço, caractere de controle, dois pontos seguidos ou ponto no começo ou no fim do domínio. Em branco, os opcionais viram nulo. O `@Email` não é usado (aceita `a@b`).
  - A expressão regular do e-mail é **linear** de propósito: ela roda mesmo num valor enorme, porque o `@Size` não impede as outras validações. Há teste com entrada hostil.
  - **Concorrência:** a última escrita vence (um administrador só), sem `@Version`.
  - **Log:** só "Settings updated". Nome, telefone e e-mail não vão para log, exceção ou `toString`.
- **Logo (Parte 9b):** o relatório vai mostrá-lo no cabeçalho; sem logo, usa o desenho padrão.
  - **No banco, não em arquivo:** o backup precisa levá-lo, e é um volume a menos no Docker. **Tabela própria** (`tb_entity_logo`, changeSet `005`), de linha única criada vazia, para o `GET /settings` informar `hasLogo` sem carregar a imagem. O banco exige `content` e `content_type` os dois nulos ou os dois preenchidos.
  - **Tipo binário:** `VARBINARY(1048576)` no Liquibase (vira `BYTEA` no PostgreSQL) e `byte[]` sem `@Lob`. `BLOB` e `@Lob` virariam `OID` no PostgreSQL, que guarda o conteúdo fora da tabela.
  - **Rotas, todas protegidas:** `PUT /settings/logo` (multipart, parte `file`, com CSRF; devolve o mesmo corpo do `GET /settings`), `GET /settings/logo` (os bytes; 404 sem logo) e `DELETE /settings/logo` (204, também sem logo). `updatedAt` do `GET /settings` fala só dos três campos de texto.
  - **Regras do arquivo:** só PNG e JPEG, decididos **pelos primeiros bytes** (o nome e o `Content-Type` enviados são ignorados; SVG pode carregar script). Até 1 MiB (413). Até 2000 pixels por lado, conferidos no cabeçalho **antes** de decodificar, porque um arquivo pequeno pode declarar uma imagem que não cabe na memória. Depois a imagem é decodificada inteira com o `ImageIO` do JDK, em memória; qualquer falha, inclusive `RuntimeException`, é 400. Um JPEG que gere **aviso** também é recusado, porque o `ImageIO` aceita JPEG truncado e só avisa. Uma recusa não altera o logo que existia.
  - **O limite de 1 MiB está em dois lugares de propósito:** no multipart (`application.properties`), que faz o Tomcat parar de ler um corpo gigante, e no `LogoImageValidator`, que é a regra e vale também para um logo que não veio de upload (a restauração do backup).
  - **Sem reencodar:** os bytes são guardados como vieram. Risco aceito: metadados (EXIF, com GPS ou autor) e bytes depois do fim da imagem ficam. Só o administrador envia e lê, e `nosniff` com a `Content-Security-Policy` impedem o navegador de executar o conteúdo.
  - **O que a validação não pega:** um PNG sem os últimos bytes ou um JPEG com lixo no meio podem ser lidos sem erro nem aviso. JPEG em CMYK é recusado.
  - **Corpo gigante sem o token CSRF:** até a Parte 11, o 413 saía no formato do Spring Boot, porque o filtro de CSRF procurava o token no formulário. **Desde a Parte 12** o token só vale no cabeçalho: sem ele, a resposta é o 403 padrão e o corpo não é lido (ver "Endurecimento da API (Parte 12)").
  - **Log:** só "Logo updated" e "Logo removed". Nunca os bytes nem o nome do arquivo.
  - **Não faz:** SVG, GIF, WebP, redimensionar, recortar, rota pública.
- **Pendência do front (CSV):** antes de baixar o CSV, avisar que o arquivo tem **dados pessoais** sem proteção, e que abrir e salvar no Excel pode alterar RG com zeros à esquerda, transformar números como `1/2` em data e remover a proteção contra fórmulas.
- **Pendência do front:** os protótipos `Configuracoes.dc.html` e `Relatorio.dc.html` têm um campo "Contato" só; precisam de **telefone** e **e-mail**.
- **Regra para as próximas migrações que gravem datas (decidida na Parte 9a):** não use `CURRENT_TIMESTAMP` sozinho. As colunas são `TIMESTAMP` sem fuso e guardam UTC, e o `CURRENT_TIMESTAMP` gravaria a hora local do servidor (3 horas atrás no horário de Brasília). `AT TIME ZONE 'UTC'` resolve no PostgreSQL, mas não no H2. A expressão que dá UTC nos dois conta os segundos desde 1970, que não dependem de fuso: `TIMESTAMP '1970-01-01 00:00:00' + EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * INTERVAL '1' SECOND`.

### CSV

Biblioteca: **Apache Commons CSV** (Apache 2.0), para exportar e importar. Substituiu a ~~OpenCSV~~ na Parte 10a: a OpenCSV engole o erro de escrita (só aparece se alguém chamar `checkError()`), o que numa exportação esconde um arquivo cortado, e traz mais dependências (`commons-beanutils`, `commons-collections`, `commons-text`...). A Commons CSV traz só `commons-io` e `commons-codec`.

#### Exportação (Parte 10a)

- **Rota:** `GET /donors/export`, protegida (login; `GET`, sem CSRF). Todos os doadores, sem filtro. Nome do arquivo gerado pelo servidor: `doadores-AAAA-MM-DD.csv` (data no fuso do servidor).
- **Formato, para o Excel brasileiro:** UTF-8 com **BOM** (sem ele o Excel estraga os acentos), separador `;`, todos os valores entre aspas (aspas internas dobradas), fim de linha `\r\n`. Uma linha por doador, com o endereço na mesma linha. Sem `id`, `createdAt` e `updatedAt`. Campo ausente = célula vazia (`""`).

| Coluna (nesta ordem) | Formato |
|---|---|
| `Nome` | texto |
| `CPF` | `000.000.000-00` |
| `RG` | texto, como gravado |
| `Data de nascimento` | `dd/MM/aaaa` |
| `Gênero` | descrição (`Masculino`) |
| `Tipo sanguíneo` | descrição (`A+`, `Falso O-`, `Sangue dourado`) |
| `Peso (kg)` | uma casa, com vírgula (`70,5`) |
| `Estado civil` | descrição (`União estável`) |
| `Telefone` | `(00) 00000-0000` ou `(00) 0000-0000` |
| `Logradouro`, `Número`, `Complemento`, `Bairro` | texto |
| `CEP` | `00000-000` |
| `Cidade`, `UF` | texto |

- **Máscara em CPF, telefone e CEP:** o Excel abre `00000007447` como `7447` e tira o zero do CEP; com a máscara o valor vira texto.
- **Injeção de fórmula** (o Excel executa a célula que começa como fórmula, mesmo entre aspas): se o valor for **zero ou mais apóstrofos seguidos de um caractere perigoso**, o exportador põe **um apóstrofo** na frente. Perigosos: `=`, `+`, `-`, `@`, tab, `\r`, `\n` e as variantes largas `＝ ＋ － ＠` (U+FF1D, U+FF0B, U+FF0D, U+FF20). Vale para todas as colunas. **A importação (10b) tem de desfazer:** quando o valor casa com "um ou mais apóstrofos seguidos de um perigoso", remove **exatamente um** apóstrofo. Contar os apóstrofos que já existiam é o que evita perda: um valor `'=abc` sai como `''=abc` e volta igual.
- **Memória:** escreve direto na resposta (síncrono, sem arquivo em disco), lendo **500 doadores por consulta**, por chave (`id > último`), com projeção no `DonorExportDTO` (sem N+1). Sem transação em volta da exportação: não segura conexão durante o download. Não é uma foto do banco: quem for editado durante a exportação pode sair antes ou depois da edição.
- **Falha:** antes de qualquer envio, erro 500 normal. Depois que parte do arquivo saiu, o status não muda mais: a exceção segue até o servidor, que **derruba a conexão**, e o navegador mostra falha no download em vez de um arquivo cortado com cara de completo. Depende de HTTP/1.1 (ver "Distribuição"). O log do servidor fica com alguns erros e avisos com pilha nesse caso (o Tomcat tenta despachar `/error` numa resposta já marcada como CSV); não têm dados de doador.
- **Log:** `Donors exported (count=N)`; na falha, a quantidade e o tipo do erro. Nunca valores.
- **Limite conhecido (do Excel, não do arquivo):** abrir e salvar no Excel pode alterar o arquivo: RG ou número com zeros à esquerda (`007`) perde os zeros, `1/2` vira data, e o Excel pode remover o apóstrofo de proteção.

#### Importação (Parte 10b)

- **Rota:** `POST /donors/import`, protegida (login) e com token CSRF, multipart com a parte `file`. O nome do arquivo e o `Content-Type` enviados **nunca** são usados. Sucesso: 200 com `{"inserted":N,"skipped":M}`; arquivo só com o cabeçalho dá zeros. Arquivo vazio ou parte ausente: 400.
- **Tudo ou nada:** qualquer linha inválida recusa o arquivo inteiro e nada é gravado. A leitura e a validação terminam antes de abrir a transação.
- **Quem já existe é pulado e contado, nunca atualizado.** Todas as linhas são validadas, inclusive as puladas.
- **CPF repetido dentro do arquivo** recusa o arquivo; há um erro em cada linha, citando a primeira e a repetida.
- **Regras:** as mesmas da API, pelas anotações de `DonorRequestDTO` e `AddressRequestDTO` (com o `Validator` chamado à mão). Fora delas só a estrutura do CSV, a conversão de data e peso, as listas (`fromId`) e o CPF repetido. `id`, `createdAt` e `updatedAt` não são importados.
- **Colunas** pelo nome, em qualquer ordem (nomes em `DonorCsvFormat.HEADER`); faltar, sobrar ou repetir é erro.
- **Tolerância de planilha (só aqui; a API continua estrita):**
  - `trim` em toda célula, **incluindo o espaço não separável** (`U+00A0`). **Exceção à ida e volta:** espaços nas pontas de RG, rua, número, bairro, cidade e complemento, que a API aceita gravar, não sobrevivem.
  - Linha com todas as células vazias (`;;;;;`) é ignorada em qualquer posição.
  - Gênero, tipo sanguíneo e estado civil aceitam **descrição ou código**, em qualquer caixa. **A UF aceita só a sigla**, em qualquer caixa (o nome por extenso é erro). Com isso a pergunta sobre minúscula e espaços na UF está fechada: a importação tolera, a API não.
  - CPF, telefone e CEP com ou sem máscara (`.`, `-`, `(`, `)` e espaços saem); zeros perdidos **não** são completados.
  - Peso com vírgula ou ponto, sem separador de milhar, com no máximo 10 caracteres. Data `dd/MM/aaaa` ou `aaaa-MM-dd`, estrita.
  - Célula vazia = ausente. Endereço todo vazio = doador sem endereço; pela metade = erro na coluna que falta.
  - Desfaz **exatamente um** apóstrofo de proteção (regra da exportação, acima).
  - O caractere nulo (`U+0000`) é recusado (o PostgreSQL não o grava). Desde a Parte 12, o nulo também é recusado, de forma central, em todo texto que vem de fora (ver "Endurecimento da API (Parte 12)").
- **Codificação:** UTF-8 com ou sem BOM; bytes inválidos recusam o arquivo (o "CSV" comum do Excel em português é Windows-1252).
- **Arquivo errado, decidido pelo conteúdo:** início de ZIP (`.xlsx`, `.ods`) ou de `.xls` diz que é uma planilha; primeira linha sem `;` e com `,` ou tab diz qual é o separador.
- **Erro por linha** (400): `StandardError` mais `totalErrors` e `errors` (`line`, `column`, `message`), no máximo 100, ordenados. `line` é a linha física do arquivo onde o registro começa (com valor de várias linhas, difere do número que o Excel mostra); `column` é o nome do cabeçalho, ou `null` quando o problema é a linha inteira. A mensagem de lista inválida repete o valor, como a API. Problema do arquivo inteiro sai como `ValidationError` no campo `file`.
- **Limites:** 5 MB (413) e 20 000 linhas de dados. **Consequência:** a exportação de uma base grande pode passar de um dos dois e não reimportar inteira; para migrar muitos doadores, o caminho é o backup.
- **UF inválida antiga** (gravada antes da Parte 9c) sai na exportação e faz o arquivo inteiro ser recusado até a UF ser corrigida.
- **Limite de bytes não limita CPU:** `new BigDecimal(texto)` é quadrático (55 s medidos para 2 milhões de dígitos, dentro dos 5 MB). Por isso o peso é recusado pelo tamanho **antes** de converter. Vale para qualquer conversão nova de texto vindo de fora.
- **Gravação:** um `INSERT` por linha (o id é `IDENTITY`, o que desliga o lote do Hibernate), com `saveAll` em blocos de 500. CPF criado por outra requisição no meio: 409 e nada gravado.
- **Multipart:** `max-file-size` 5 MB, `max-request-size` 6 MB, `file-size-threshold` 6 MB (acima do limite do arquivo: nada vai para o disco). O logo mantém 1 MB pelo `LogoImageValidator`.
  - **Consequência que existia até a Parte 11:** um envio de até 6 MB era lido para a memória **inclusive de quem não fez login**, porque o filtro de CSRF procurava o token no formulário. **Resolvido na Parte 12**: o token só vem do cabeçalho.
  - Acima de 6 MB o Tomcat pode derrubar a conexão em vez de responder 413.
- **Log:** `Donors imported (inserted=N, skipped=M)` e, na recusa, `Donor import rejected (errors=K)`. Nunca valores, nomes, CPF ou nome de arquivo. O H2 punha o CPF no log do Hibernate (`org.hibernate.orm.jdbc.error`) numa corrida de CPF (vale também para o `POST /donors`); desde a Parte 15 esse logger fica desligado só no perfil `test` (ver "Logs sem dados pessoais (Parte 15)"). No PostgreSQL (`dev` e `prod`) o driver não traz os valores (`logServerErrorDetail=false`), **conferido no `prod` do compose** (log do app, do `db` e do `proxy`), e o log do servidor PostgreSQL também foi fechado na Parte 15.
- **Bug que existia até a Parte 11 (resolvido na Parte 12):** `U+0000` num campo de texto dava **500** no PostgreSQL em `POST` e `PUT /donors` e na busca. `PUT /settings` **não** era afetado: a regra de caractere de controle já o recusava.
- **Pendências do front:**
  - Mostrar o erro por linha (linha, coluna, mensagem e o total).
  - Avisar que abrir e salvar de novo numa planilha pode estragar zeros à esquerda do RG, transformar `1/2` em data e remover o apóstrofo de proteção.
  - Conferir o tamanho (5 MB) antes de enviar.

### Relatório (Parte 11)
O relatório é uma lista A4 impressa. **O front monta a página e imprime; o backend só entrega os dados.** Duas rotas, ambas protegidas:
- **`GET /donors/ids?search=`** devolve `{ "total": N, "ids": [ ... ] }`: os ids de **todos os resultados da busca**, para o botão "Selecionar todos (N)". A ordem é a da listagem (nome e depois id). O `search` tem o mesmo significado do `GET /donors` porque **chama o próprio `DonorService.findAllPaged`** (nenhum predicado foi copiado: armadilhas #8 e #9), pedindo uma linha a mais que o limite. Lê no máximo 501 linhas de resumo e olha o total. Até 500 resultados: 1 consulta; com 501 ou mais: 2 (dados e contagem). Sem resultado: 200 com lista vazia.
- **`POST /reports/donors`** (com CSRF), corpo `{ "ids": [ ... ] }`, resposta 200 `{ "issuedAt", "entity", "total", "donors", "notFound" }`. `entity` é o `SettingsDTO` (nome, telefone, e-mail, `hasLogo`; o logo continua vindo de `GET /settings/logo`). `donors` usa o `DonorDTO` com **todos os campos** e o endereço completo (`address: null` sem endereço). `total` é o tamanho de `donors`.
- **Limite de 500, uma constante só (`ReportLimits.MAX_DONORS`), nas duas rotas.** Por quê: o relatório é impresso (mais que isso não cabe em papel de forma útil), limita o tamanho do `IN` da consulta e da resposta, e deixa o front decidir antes (ele já sabe o total pela listagem). Na busca com mais de 500 resultados: **400** "A busca tem mais de 500 doadores. Refine a busca: o relatório aceita até 500." (`StandardError`).
- **O limite do POST conta a lista como chegou (decidido pelo Diego):** 501 ids com repetidos dão 400, mesmo que unidos caibam em 500. Assim o limite também protege o corpo e o `IN`.
- **Validação da lista (400):** vazia, mais de 500, `null`, id nulo, `0`, negativo, texto no lugar de número e corpo que não é JSON. Erro de campo vem como `ValidationError` (`ids` ou `ids[2]`); JSON ilegível, como `StandardError`.
- **Ordem:** `donors` sai por **nome e depois id**, não na ordem dos ids recebidos (é uma lista impressa).
- **Ids repetidos** são unidos. **Id que não existe mais** (excluído entre a seleção e a emissão) **não é erro**: o doador é omitido e o id vai em `notFound` (só ids, em ordem crescente, sem repetir), para o front avisar. Todos inexistentes: 200 com `donors` vazio.
- **Uma consulta para os doadores (armadilha #10):** `SELECT d FROM Donor d LEFT JOIN FETCH d.address WHERE d.id IN :ids ORDER BY d.name, d.id`. O `LEFT` mantém o doador sem endereço. Com a configuração da entidade, o relatório faz **3 consultas** para 1 ou para 500 doadores (o teste compara os dois).
- **Troca decidida ("todos os campos"):** o relatório devolve o `DonorDTO` inteiro, para o formato impresso mudar sem mexer no back. Trafega mais dado para o navegador, mas é o mesmo que o administrador já lê em `GET /donors/{id}`. **O front imprime só o que o protótipo mostra.**
- **Pacote `report`** (`dto`, `resources`, `services`): usa `DonorService`, `DonorRepository`, `DonorDTO` e o `SettingsService`. **Nada fora de `report` pode referenciá-lo** (`ReportPackageIsolationTest`), e o `settings` continua sem referenciar nada fora dele. O 400 do limite sai num `@ControllerAdvice` do próprio `report`, para o `ResourceExceptionHandler` não importar nada dele. Única mudança fora do pacote: um método novo no `DonorRepository`.
- **Por que `GET /donors/ids` mora em `report`, e não em `donor`:** a URL é dos doadores, mas o limite e a exceção são do relatório, e o código de doadores não pode referenciar o `report`. O caminho literal ganha de `/donors/{id}` (como `/donors/export`), e um teste prova.
- **Sem estado e sem disco:** nada guardado no serviço, nada gravado, nenhum relatório "salvo"; cada chamada é independente. A resposta sai com `Cache-Control: no-store` (cabeçalhos globais).
- **Log:** só `Report generated (count=N, notFound=M)` e `Donor ids listed (count=N)`. Nunca nome, CPF nem ids. O `toString` do DTO do relatório é escondido.
- **Corpo da requisição:** o JSON é lido inteiro antes da validação. Na Parte 11 não havia limite global, e a frase "só o administrador logado chega a enviar o corpo" valia **só para as rotas protegidas**: as públicas (login, primeiro uso e recuperação) recebem corpo de qualquer pessoa (medido na Parte 12: 100 MB em `POST /auth/login` esgotava a memória, 500). **Resolvido na Parte 12** com o limite global de 64 KiB.
- **Para o front:**
  - Desabilitar "Selecionar todos" quando o total da listagem passar de 500.
  - Avisar o usuário quando vier `notFound`.
  - Imprimir só os campos do protótipo.
  - O protótipo do relatório precisa de **telefone e e-mail** no lugar do "Contato" único (já anotado em "Configurações da entidade").
  - Na tela de importação CSV, o erro de lista mostra só os códigos, embora a importação aceite a descrição ou o código: explicar isso ao usuário.
- **Backlog (do relatório):** os três itens que estavam aqui (nulo, token só pelo cabeçalho e limite do corpo) foram resolvidos na Parte 12.

### Endurecimento da API (Parte 12)

Três pendências de segurança de partes anteriores, fechadas em código que já existia. Para cada uma, o teste que falha veio antes do conserto.

- **Caractere nulo (`U+0000`).**
  - **Entradas de texto de fora:** corpos JSON (`name`, `rg` e os campos do endereço; configurações; login; primeiro uso; troca de senha; recuperação) e parâmetros de consulta (`search` da listagem e de `/donors/ids`). Mesmo com `U+0000`, `cpf`, `phone`, `zipCode`, os enums e o `PUT /settings` já eram recusados pelas regras de formato. O `orderBy`, `direction`, `page` e `size` com `%00` não davam 500. `/donors/%00` no caminho já dava 400 do Tomcat (página HTML, fora do formato padrão). Dava **500** no PostgreSQL: `name`, `rg` e os cinco campos de texto do endereço (`POST`), `name` (`PUT`) e o `search` das duas buscas.
  - **Mecanismo central:** um desserializador de `String` do Jackson (módulo registrado como bean; vale para todo texto de todo corpo JSON, inclusive de um campo criado depois) e um `HandlerInterceptor` que olha só a query string crua, sem pedir parâmetro (pedir faria o servidor ler um corpo de formulário ou multipart). Anotar DTO por DTO foi descartado: um campo novo esquecido voltaria a dar 500, e a anotação não cobriria o `search`. `%2500` é o texto literal `%00` e passa. Limite conhecido: um futuro `List<String>` não passa pelo desserializador de `String`; se surgir, tratar à parte.
  - **Resposta:** 400 `StandardError`, título "Requisição inválida", mensagem fixa "O texto enviado contém um caractere inválido (caractere nulo).", sem ecoar o valor nem o nome do campo. A importação de CSV continua recusando o nulo com a mensagem de antes.
  - **Mudança de contrato (de propósito):** o nulo no nome de `PUT /settings` deixa de dar erro por campo (400 "Dados inválidos") e passa ao 400 padrão acima; no login (antes 401) e no código de configuração (antes 403 com `attemptsLeft`) vira 400 e **não conta como tentativa**, porque nenhum palpite foi conferido.
- **Token CSRF só pelo cabeçalho.** O token vale **somente** em `X-XSRF-TOKEN` (`HeaderOnlyCsrfTokenRequestHandler`), nunca como `_csrf` na query string, no formulário ou numa parte do multipart. Sem o cabeçalho a resposta é o 403 padrão e o corpo **não é lido**, inclusive o multipart de quem nem fez login (prova: teste com servidor real e socket cru, que declara 1 MB, envia o começo e espera o 403). **Para o front:** nada muda, ele já envia o cabeçalho; só deixa de funcionar quem mandava o token no formulário. Cookie, rotas públicas e console do H2 ficam como eram. No código de teste, o `csrf()` do Spring Security Test envia `_csrf`: os helpers agora usam `csrf().asHeader()`. Não provado: que nenhum código futuro leia o corpo antes do login.
- **Limite global de 64 KiB** (`app.max-body-size`, `BodySizeLimitFilter`).
  - **Por que 64 KiB:** o maior corpo legítimo hoje é uma lista de 500 ids (poucos KB) e os cadastros têm campos curtos.
  - **Duas barreiras:** o `Content-Length` declarado acima do limite recusa **sem ler** o corpo; e os bytes realmente lidos são contados (corpo em pedaços não tem `Content-Length`, e o declarado pode mentir). Nada do corpo é guardado nem vai para o log. Exatamente 64 KiB passa; um byte a mais, 413 `StandardError` ("O corpo da requisição é grande demais. O limite é 64 KB.").
  - **Onde está:** é um filtro de servlet com ordem anterior à do Spring Security (-100) e à do filtro que lê formulários de `PUT`/`DELETE` (-9900). Por isso vale também para as rotas **públicas** e para quem não tem login (sem login e com corpo grande: 413, não 401).
  - **Upload fora do limite, só por método e caminho exatos:** `POST /donors/import` e `PUT /settings/logo`, sem olhar o `Content-Type`; eles mantêm os limites de 5 MB, 6 MB e 1 MB. Todo o resto cai no lado seguro.
  - **Multipart fora das duas rotas:** recusado logo no início, sem ler, com **415** (o problema é o tipo de conteúdo que a rota não aceita, não o tamanho) e `StandardError`, sem diferenciar maiúsculas. Motivo, comprovado com servidor real: o Tomcat lê as partes do multipart direto da conexão, não pelo fluxo contado; sem esta regra, um multipart em pedaços para `/auth/login` escaparia da contagem e ficaria limitado só pelo teto de 6 MB.
  - **Cabeçalhos do 413 e do 415 antecipados:** como o filtro roda antes do `HeaderWriterFilter`, a resposta leva só `X-Content-Type-Options: nosniff` e `Cache-Control: no-store` (postos à mão). Faltam CSP, `X-Frame-Options`, `Referrer-Policy`, `Pragma` e `Expires`: é um erro JSON sem conteúdo ativo. O 413 por contagem (dentro do MVC) leva todos.
  - **Conexão fechada:** quem envia um corpo enorme sem o token (403) ou acima do limite pode ver a conexão fechada em vez da resposta, porque o Tomcat só descarta até 2 MB do corpo não lido antes de fechar. Medido: com 100 MB, o `curl` recebeu o 413.
  - **Medição antes do conserto** (`POST /auth/login`, sem login, JVM com 256 MB): 20 MB deu 401 em 0,15 s; 100 MB deu **500** (`OutOfMemoryError`). Depois: 413 em milissegundos nos dois.
- **Limites conhecidos:** um formulário `application/x-www-form-urlencoded` enviado em pedaços e lido por `getParameter` é lido pelo Tomcat direto da conexão, sem passar pela contagem do filtro. Hoje nenhuma rota `POST` chama `getParameter`, e o teto é o do Tomcat (2 MB). Se alguma rota passar a usá-lo, tratar à parte.
- **Ficou de fora:** limitar tentativas ou taxa de requisições, `client_max_body_size` do proxy (etapa de Docker), auditoria e qualquer mudança de contrato para entrada válida.
- **Ideia registrada, não desenvolvida:** trilha de auditoria dos eventos sensíveis (ver "Ideias para depois da entrega" no ROADMAP).

### Backup criptografado (Parte 13)

Arquivo **da aplicação** (não é um `pg_dump`): JSON versionado, comprimido e cifrado. Funciona por tela, sem acesso ao servidor do banco, e os testes o exercitam em H2.

- **Rotas.**
  - `POST /backup/export`: protegida (401 sem login, 403 sem `X-XSRF-TOKEN`). Corpo `{"password","confirmation"}`; devolve o arquivo (`application/octet-stream`, `Content-Disposition: attachment; filename="backup-AAAA-MM-DD.drbak"`, só a data no nome, `no-store`). É `POST` porque a senha não pode ir em URL nem em cabeçalho.
  - `POST /setup/restore`: **pública** (entra em `PUBLIC_ROUTES`, sem CSRF, como o resto do primeiro uso). Cabeçalho `X-Setup-Code` com o código de primeiro uso; corpo `application/octet-stream` cru (não é multipart): **2 bytes (big-endian) com o tamanho da senha em UTF-8, a senha (até 1 KiB) e o arquivo**. Resposta 200 `{"donors":N,"withAddress":M}`.
- **Senha do backup.** Escolhida na hora, digitada duas vezes, **não** é a do administrador e o sistema não as amarra. Segue o `PasswordPolicy` (mínimo 15 caracteres): o arquivo pode ser atacado offline para sempre. Normalizada em **NFC** (e depois UTF-8) na exportação e na restauração, então um backup feito com "e + acento" restaura com "é". **Sem a senha não há como recuperar o arquivo**, e não há como resetá-la: o front tem de dizer isso antes de gerar.
- **Formato do arquivo (versão 1).** Cabeçalho de 46 bytes: `DRBACKUP` (8), versão do formato (u16), `flags` reservado (u8, 0), id do KDF (u8, 1 = Argon2id v1.3), memória em KiB (u32), iterações (u8), paralelismo (u8), sal (16, aleatório), nonce (12, aleatório). Corpo: `AES-256-GCM(gzip(JSON UTF-8))` mais a tag de 16 bytes. **O cabeçalho inteiro é dado autenticado (AAD)**: sal, nonce e parâmetros já entram na chave, mas a versão e o `flags` não; sem a AAD, trocar a versão passaria despercebido. A chave é **nova a cada arquivo** (sal novo), e o nonce também.
  - Argon2id: **64 MiB, 3 iterações, paralelismo 4** (RFC 9106, segunda recomendação), medido nesta máquina em cerca de 140 ms (BC 1.87; o BC roda as faixas em sequência, então o paralelismo não acelera). Mais memória (256 MiB: 0,7 s) custaria heap num servidor pequeno.
  - Por que gzip: o JSON é repetitivo; 20 000 doadores são 8 MB de JSON. O risco clássico de comprimir antes de cifrar (CRIME/BREACH) exige um atacante que injeta texto e observa o tamanho; aqui o arquivo é baixado uma vez pelo administrador.
  - **JSON:** `format`, `formatVersion`, `createdAt`, `administrator` (usuário, hash da senha, hash do código de recuperação, datas), `settings`, `logo` (ou `null`, base64), `donors` (todos os campos, datas de criação e alteração, `address` ou `null`) e, **no fim**, `counts` (doadores, endereços, logo), calculado do que foi escrito e conferido na leitura **antes do commit**.
- **O que entra e o que não entra.** Entram: doadores com endereço, configurações, logo e o administrador (o **hash** da senha, nunca a senha, e o hash do código de recuperação, sem o qual a recuperação ficaria morta). Não entram: sessões (em memória), contadores de tentativas, o código de primeiro uso, os `id`s e a coluna `singleton`. O carimbo que encerra sessões é o SHA-256 do hash da senha: voltando o hash, ele volta sozinho.
- **Política de versão.** O arquivo carrega uma versão **própria** (um inteiro), não os ids do Liquibase (os changeSets puderam ser reorganizados até a primeira versão, como na Parte 16c, por tabela e sem baseline único). Versão **mais nova** que a suportada: **422** "gerado por uma versão mais recente, atualize a aplicação", recusada antes de derivar a chave. Versão mais antiga: cada versão nova traz leitor para as anteriores; hoje só existe a 1.
- **A rota pública, em ordem** (nada do corpo é lido antes do passo 5):
  1. o `Content-Length` declarado acima do limite recusa com 413, sem ler;
  2. já existe administrador: 404;
  3. código de primeiro uso: o **mesmo** `SetupCodeVerifier` e o mesmo contador de tentativas do resto do primeiro uso (403 com `attemptsLeft`, 429 com `Retry-After`); ausente conta como tentativa;
  4. já existem doadores: 409;
  5. só então o corpo é lido (contado, também em pedaços), a senha é lida e o arquivo é decifrado.
  - **Multipart nessa rota é recusado com 415** antes de tudo, sem verificar o código (só `POST /donors/import` e `PUT /settings/logo` pulam essa checagem). Corpo cru e não multipart porque o Spring lê o multipart inteiro **antes** do controlador, e porque o teto multipart é global (5 MB e 6 MB): subi-lo afrouxaria a importação e o logo.
  - **Limite de tamanho:** `app.backup.max-file-size=16MB` (mais 2 KiB do quadro da senha), só nessa rota, no `BodySizeLimitFilter` (que agora aceita um limite por rota). O 64 KiB global e os limites do upload não mudaram. Medido com 20 000 doadores: 0,7 MB (dados muito repetitivos) a 1,7 MB (nomes e ruas aleatórios); o logo soma até 1,4 MB; cerca de 3 MB no máximo, vezes 4, arredondado: 16 MB. Acima disso a exportação recusa com 422 (um arquivo que a restauração não aceitaria).
  - **Descomprimido:** `app.backup.max-uncompressed-size=256MB`, contra um arquivo que expande sem fim: o JSON legítimo de 20 000 doadores tem 8 MB e a compressão mais forte medida foi 11,7 vezes (um arquivo no limite pode ter cerca de 190 MB). A leitura é em fluxo: o teto custa tempo, não memória.
  - **Por que o anônimo não consegue forçar nada caro:** sem o código certo recebe 403 antes de o corpo ser lido e antes de qualquer Argon2; com 5 erros, o bloqueio (5 minutos, dobrando até 1 hora). Quem tem o código já poderia criar o próprio administrador por `/setup/admin`: restaurar não dá poder novo.
  - **Abuso do Argon2:** os parâmetros do cabeçalho vêm de quem enviou. Limites aceitos: memória de 19 456 a 131 072 KiB, iterações de 2 a 10, paralelismo de 1 a 8, KDF 1; fora disso, "não é um backup" **sem derivar a chave**. Um `Semaphore(1)` deixa uma derivação por vez (no máximo 128 MiB de heap): outro pedido recebe **429 com `Retry-After`**.
  - **Corrida com `/setup/admin`:** o banco decide. A restauração insere o **administrador primeiro**; o `singleton` é `UNIQUE`, então o segundo `INSERT` falha (no PostgreSQL espera o commit do primeiro) e quem perde responde 404, como um sistema já configurado.
- **Restauração tudo ou nada.** Uma transação: administrador, configurações, logo, doadores em blocos de 500, conferência das contagens. Qualquer problema desfaz tudo. As **regras do sistema valem**: cada doador passa pelo `DonorRequestDTO` e pelo mesmo `Validator` e enums da API (CPF, UF, tamanhos, `@Past`...), e CPF repetido no arquivo é recusado. 422 com `errors` do tipo `"doador 17: CPF inválido."` (posição e regra, nunca o valor; até 20). Consequência: um doador antigo com UF inválida (ver Parte 9c) faz o backup ser recusado na restauração até a UF ser corrigida.
  - **Ids não são preservados** (o banco gera novos): não mexe em sequência nenhuma, então criar um doador depois não colide, e nada persistente referencia o id. O endereço é ligado ao doador pelo CPF. **`created_at` e `updated_at` são preservados**, por isso a restauração usa SQL (as entidades reescrevem `createdAt`). O custo: as colunas estão escritas à mão; `BackupColumnsCoverageTest` falha se uma migração acrescentar uma coluna que o backup não conhece.
  - As linhas de configurações e de logo já existem por migração (`singleton`): a restauração as **atualiza** (e insere só se faltarem).
  - Só em instalação nova: **sem administrador e sem doadores**. Nas instalações `dev` e `test` os doadores de exemplo da migração contam como doadores (409); subir com `--spring.liquibase.contexts=prod` para restaurar.
- **`canRestore` em `GET /setup/status`.** Verdadeiro só sem administrador e sem doadores, sem contagens. É uma dica para o front não oferecer a opção à toa; a rota de restauração confere por conta própria. O pacote `auth` só conhece a interface `RestoreAvailability`; quem responde é o pacote `backup`.
- **Consistência.** O export lê numa única transação `REPEATABLE_READ`, só leitura (no PostgreSQL, um retrato do mesmo instante), em fluxo (fetch size 500): nunca uma lista de tudo. O arquivo é montado em memória (nada em disco) e só então a resposta começa: um erro no meio vira 500 limpo, não um arquivo cortado.
- **Medidas** (20 000 e 40 000 doadores, importados pela rota de CSV; JVM `-Xmx512m`): exportar 0,3 s (20 mil) e 0,5 s (40 mil) em H2, 0,6 s no PostgreSQL; restaurar 40 mil em 1,5 s (H2) e 2,5 s (PostgreSQL). Arquivo de 40 mil: 2,3 MB. A restauração de 40 mil doadores funciona com `-Xmx112m` (inclui os 64 MiB do Argon2).
- **Privacidade.** Só contagens no log. Senha e chave apagadas da memória (`Arrays.fill`) assim que não servem mais; a `String` da senha, que veio do JSON, não pode ser apagada: limite conhecido. `toString` dos DTOs esconde o conteúdo. O arquivo não tem texto legível (teste procura nome, CPF, configuração e cidade nos bytes).
- **Sem proteção (limites honestos).** Senha fraca que passe pela política (ela mede tamanho, não força); metadados visíveis (tamanho aproximado, versão, parâmetros); nada limita palpites de senha **depois** do código de primeiro uso; o arquivo pode ser apagado ou trocado por outro válido; o código de primeiro uso continua sendo o único portão da rota pública.
- **Ficou de fora:** restaurar por cima de um sistema em uso, agendamento, envio para a nuvem, backup incremental, a tela (front), auditoria.

### Front-end (`frontend/`)
- React com Vite e TypeScript, aplicando o layout dos protótipos (seção 9).
- Máscara de campos com biblioteca mantida (ou implementação própria).
- Interceptor: tratar erro **sem** `response` (back fora do ar).
- Login: enviar o corpo codificado corretamente (senha com `&`, `+` ou `%` precisa autenticar).
- Redirecionamento de 401/403 decidido pelo roteador.
- **Fonte única para as opções** (gênero, estado civil, grupo sanguíneo): o back expõe as opções e o front só consome.

### Distribuição
- **Docker (essencial):** `compose` com PostgreSQL, back e front. O front é construído em etapas (build do Vite e servido por um servidor web) e as chamadas à API passam pelo mesmo endereço (`/api`), o que dispensa configurar o endereço do back no front e evita problemas de CORS. As variáveis de ambiente ligam as partes (banco ↔ back). `docker compose up` sobe tudo do zero.
- **Proxy em HTTP/1.1:** o proxy reverso precisa falar HTTP/1.1 com o backend (no nginx, `proxy_http_version 1.1`). Em HTTP/1.0, o fim da conexão vale como fim do arquivo, e uma exportação interrompida pareceria completa.
- **Limite de corpo no proxy:** `client_max_body_size` (no nginx) um pouco acima de 6 MB, para um envio gigante parar antes do backend. **Exceção: `POST /setup/restore`** (restauração de backup) aceita até 16 MB (`app.backup.max-file-size`) mais 2 KiB do quadro da senha: o proxy precisa de um `location` próprio com `client_max_body_size 17m`, senão a restauração falha com 413 do proxy.
- **README de "como rodar":** uso com Docker e, para quem prefere, subir cada parte à mão (banco, back, front) com as variáveis de ambiente.
- **Opcional, só se sobrar vontade: instalação em um comando** (ideia do estilo Jellyfin: a pessoa não baixa nem instala nada à mão). Como o banco de uso é o PostgreSQL, o script precisa instalar e configurar o banco. O script:
  - **Linux:** `curl -fsSL <url>/install.sh | sudo bash`. Baixa a última *release* do GitHub, confere o **checksum**, instala o Java (ou usa um runtime embutido via `jpackage`/`jlink`), cria um usuário de serviço sem privilégios, grava os segredos gerados na hora, registra um serviço **systemd** e abre o endereço local. Também precisa de `uninstall` e de atualização que preserve os dados.
  - **Windows:** `irm <url>/install.ps1 | iex` (PowerShell) ou um instalador `.exe`/`.msi` gerado na própria *release*. Mesmo roteiro, registrando um serviço do Windows. Versões descontinuadas do Windows não são alvo.
  - **Cuidados:** o script é publicado no repositório (qualquer um lê antes de rodar), nunca tem senha dentro, não usa `Todos:F`, é idempotente (rodar duas vezes não quebra) e registra o que fez. O `curl | bash` é prático, mas pede confiança: oferecer também o download manual com checksum.
  - **Lançador** que espera a porta responder (em vez de `TIMEOUT` fixo) e um único jeito de iniciar (serviço **ou** lançador, não os dois).
- **Seção "Segurança e limites" do README** (hoje em `docs/SEGURANCA.md`; publicada na Parte 14, quando o backup cifrado e o `docker-compose` passaram a existir; este é o texto original):

  > **Segurança e limites.** O sistema protege o acesso pela aplicação (login, sessão, CSRF). Ele **não cifra os dados no banco**: quem tiver acesso ao servidor ou ao banco tem acesso a tudo, inclusive ao comando de redefinição do administrador. Por isso: não exponha o PostgreSQL na rede (deixe-o acessível só ao sistema); proteja o `.env` (permissão restrita) e use disco cifrado no servidor; guarde os backups em local seguro (o arquivo é cifrado, mas a senha dele não é recuperável); use HTTPS na frente do sistema. Os dados dos doadores são pessoais: quem instala e opera o sistema é responsável por protegê-los. O projeto é distribuído sob a licença MIT, sem garantias.


### Docker (Parte 14)

Um `docker compose` com três serviços, a **mesma imagem** em todos os ambientes: o que muda é o `.env` (modelos em `deploy/env/`: `local`, `proxmox`, `vps`).

```
  navegador / curl
        │  só o proxy publica porta (PROXY_PORT)
        ▼
   ┌─────────┐   rede interna    ┌─────────┐          ┌──────────────┐
   │  proxy  │ ────────────────► │   app   │ ───────► │      db      │
   │ (nginx) │   IP fixo         │ Spring  │  db:5432 │ PostgreSQL 17│
   └─────────┘                   └─────────┘          └──────────────┘
                                  volume app-data       volume db-data
                                  (setup-code.txt)      (os dados)
```

**Ordem de subida.** `db` (healthcheck `pg_isready`) → `app` (`depends_on: service_healthy`; healthcheck próprio) → `proxy` (espera o app saudável). Os três têm `restart: unless-stopped`. O healthcheck do app não tem dependência nova nem programa instalado: o `bash` da imagem abre `/dev/tcp/127.0.0.1/8080` e confere o `200` de `GET /setup/status` (rota pública). O `start_period` (60 s) evita contar como falha o tempo do Liquibase. O Liquibase continua criando as tabelas; o banco só nasce vazio (`POSTGRES_DB`), sem `/docker-entrypoint-initdb.d`.

**A imagem.** `eclipse-temurin:25.0.5.1_2-jdk-noble` compila (`./mvnw -DskipTests package`: os 841 testes rodam no CI e no `./mvnw test`, não dentro do `docker build`, que seria lento e frágil num notebook fraco) e `...-jre-noble` roda. Ubuntu, nunca Alpine (musl e as fontes do `java.desktop`). O jar é separado em camadas (dependências, loader, aplicação), então uma mudança de código regrava só a última. Usuário `app` (uid 10001), `/app/data` criada e entregue a ele **antes** de `USER` e `VOLUME` (um volume nomeado novo herda o dono da pasta da imagem). Sistema de arquivos somente leitura (`/tmp` em tmpfs), `cap_drop: ALL`, `no-new-privileges`. `-XX:MaxRAMPercentage=65` (a heap acompanha o limite do contêiner) e `-XX:+ExitOnOutOfMemoryError` (um `OutOfMemoryError` derruba o processo e o `restart` o levanta, em vez de deixar o app meio vivo).

**Medidas (notebook de 8 GB).** Build do zero, sem cache de camadas: 31 s (o cache do Maven fica no BuildKit; o primeiro build da máquina levou 33 s); a memória disponível do notebook caiu cerca de 600 MB durante o build. Imagem: 571 MB (o JRE é a maior parte). `up` de volume vazio até o proxy saudável: 48 s. **Memória:** a restauração de 20 000 doadores (backup de 1,4 MB) leva 1,7 s e passa com `256m`; com `224m` o app morre com `OutOfMemoryError` (heap de 145 MB); com `192m` ou menos nem sobe. O padrão é o mínimo mais 25%: `APP_MEM_LIMIT=320m`. Em repouso o `docker stats` mostra o app perto do limite: a JVM guarda a heap que cresceu na subida, não é dado vivo.

**Volumes e o código de primeiro uso.** `db-data` guarda o PostgreSQL; `app-data` guarda o `setup-code.txt`. O código sobrevive a recriar o contêiner. Ciclo medido: (a) com o administrador já criado o arquivo é apagado e, se só o `db-data` for apagado, o app gera um código **novo** na subida; (b) com o arquivo ainda lá (administrador não criado), apagar só o `db-data` reaproveita o mesmo código, que continua valendo para o banco novo (o código não está ligado ao banco); (c) criado o administrador, o arquivo some e o código não é mais impresso. Ler o código depois que o log passou: `docker compose exec app cat /app/data/setup-code.txt`. Com `SETUP_CODE` definido no `.env` o sistema não grava arquivo nenhum.

**Dados e recuperação.** `down` mantém tudo; `down -v` apaga os volumes e o sistema volta ao primeiro uso; recriar só o contêiner do banco mantém o volume. Para reinstalar: exportar o **backup criptografado** (Parte 13), subir do zero e restaurar na tela de primeiro uso (`POST /setup/restore`). Provado dentro do compose, pelo proxy, com 20 000 doadores.

**Decisões de segurança.** O banco **nunca** é publicado no `compose.yaml`; o `compose.dev.yaml` o publica só em `127.0.0.1:${DB_DEV_PORT:-15432}` (a 5432 do host costuma ser de outro PostgreSQL). Segredos só no `.env` (fora do Git), obrigatórios com `${VAR:?mensagem}`: sem `DB_PASSWORD` o compose nem sobe, e não há senha padrão. Perfil `prod`: sem doadores de exemplo (`canRestore:true` provado) e nenhum valor padrão de segredo. Logs com rotação (`json-file`, 10 MB, 3 arquivos). Versões fixas (`postgres:17.12`, `nginx:1.30.9`, Java `25.0.5.1_2`), nunca `latest`.

**O proxy (nginx).** `client_max_body_size 6m` em geral e `17m` só em `location = /setup/restore` (16 MB de arquivo mais o quadro da senha); acima disso, o 413 é do nginx, em JSON no formato do `StandardError`. Abaixo e acima dos limites do app, o 413 é do app (`64 KB` em JSON, `16 MB` na restauração, `415` para multipart em rota que não é de upload). `proxy_http_version 1.1`; `proxy_request_buffering` **ligado** em todas as rotas (um cliente lento segura uma conexão do nginx, não uma thread do Tomcat; o custo é um temporário de até 17 MB em `/var/cache/nginx`, que o nginx grava sem problema). Consequência aceita: no `/setup/restore` o nginx lê o corpo todo antes de o app conferir o código de configuração. `proxy_set_header` **não é herdado** quando a `location` define o seu: por isso os cabeçalhos ficam num arquivo (`proxy-headers.conf`) incluído em todas as `location`. Sem `add_header` nem `proxy_hide_header`: os cinco cabeçalhos de segurança do app chegam uma vez só. `server_tokens off`. O `proxy_pass` usa variável e o `resolver` do Docker: sem isso o nginx grava o IP do app na subida e, se o app for recriado com outro IP, passa a responder 502 até ser reiniciado (visto no experimento 10). Sem `envsubst`: não há valor a injetar, o arquivo é estático. Um erro 502 do nginx é HTML (não passa pelo `StandardError`).

**O IP do cliente.** `APP_TRUSTED_PROXIES` só aceita IPs literais, então o proxy tem **IP fixo** numa rede com sub-rede fixa (`NETWORK_SUBNET`, `PROXY_IP`; se colidir com a LAN ou a VPN, troque os dois no `.env`). O compose passa `APP_TRUSTED_PROXIES=${PROXY_IP}` e `server.forward-headers-strategy` continua `none` (o app usa o próprio `RemoteIpValve`). O nginx usa `X-Forwarded-For $remote_addr` (sobrescreve o que o cliente mandou); se um dia houver outro proxy ou CDN na frente, isso muda. **Prova (V-7):** 7 logins errados, cada um com um `X-Forwarded-For` falso diferente, bloqueiam no 5º (o limite do app é 5 erros): o cabeçalho falso não vale; um segundo cliente (contêiner com outro IP) entra normalmente: o app enxerga o IP real de cada um. Falando direto com o app (sem passar pelo nginx) a partir de um contêiner que não é o proxy, o `X-Forwarded-For` falso também é ignorado. Com `APP_TRUSTED_PROXIES` vazio todos viram o IP do proxy e um cliente bloqueia o outro (experimento 3). Do host, o IP real que o app vê é o do gateway da rede do Docker (`172.30.0.1`), porque a porta publicada passa pela NAT do Docker; no Docker Desktop ou rootless isso é igual ou pior. O bloqueio do **código de configuração** (`/setup/code/verify`, `/setup/restore`) é **um contador só**, sem agrupar por IP: o `X-Forwarded-For` não o afeta, e quem erra 5 vezes bloqueia todos por 5 minutos. O agrupamento por IP existe só no login.

**Cookies e HTTPS.** O nome real da propriedade é `server.servlet.session.cookie.secure` (lida por `SecurityConfig` e `AuthResource`); o compose a define por `SERVER_SERVLET_SESSION_COOKIE_SECURE` a partir de `COOKIE_SECURE` (obrigatória). Provado com `curl -i`: `false` dá `donor_registry_session` e `XSRF-TOKEN` sem `Secure`; `true` dá os dois com `Secure`. Local e Proxmox em HTTP: `false`; VPS com HTTPS: `true`. O sintoma de errar: com `true` em HTTP o login responde 204 e o `curl` com cookie jar não guarda a sessão; no navegador o cookie `Secure` é descartado e toda requisição seguinte é 401. O `X-Forwarded-Proto` chega ao app: em HTTPS o app envia `Strict-Transport-Security` (em HTTP não). HTTPS **não vem pronto**: `deploy/nginx/https.conf.example` (inativo, com o passo a passo para a VPS com certbot ou Caddy). Testado por mim: o mesmo arquivo com certificado autoassinado (login, cookies `Secure` e sessão por HTTPS funcionam). **Não testado por mim:** emissão e renovação com Let's Encrypt na VPS, o LXC do Proxmox (precisa de `nesting` para rodar Docker) e acesso por VPN.

**`reset-admin` no contêiner.** `docker compose run --rm app reset-admin`: contêiner próprio, com o `-it` implícito quando há terminal (sem terminal o comando recusa e sai com 1, como no PLANO). **Não** use `exec`: ele criaria uma segunda JVM no mesmo contêiner (a mesma memória, o Argon2 por cima). Testado: não sobe servidor nem ocupa porta, não regrava o `setup-code.txt`, imprime só o código de recuperação novo e a senha nova entra. Ele **roda o Liquibase** (ao subir o contexto), então com uma imagem mais nova que o banco ele aplicaria migrações pendentes.

**O que cada experimento de "quebrar o ambiente" ensinou:** (1) o healthcheck não é enfeite: sem ele o app cai com `Connection refused` e só se recupera pelo `restart`, depois de várias voltas; (2) o volume nomeado é o que guarda os dados, e `down` + `up` sem ele cria um banco vazio (os dados antigos continuam no volume antigo); (3) `APP_TRUSTED_PROXIES` vazio junta todos no IP do proxy; (4) o `Secure` num ambiente HTTP "funciona" no `curl` e falha no navegador; (5) sem `proxy_http_version 1.1` a restauração ainda funciona (o nginx já bufferiza o corpo), o risco está nas respostas longas; (6) `client_max_body_size` pequeno corta a restauração no nginx, em JSON; (7) sem `java.desktop` o app **nem sobe** (o Spring usa `java.beans`), não só o logo falha; (8) `OutOfMemoryError` com `ExitOnOutOfMemoryError` vira reinício, com a causa no log; (9) o limite do contêiner abaixo do que a JVM precisa vira *OOM-kill* do kernel, em laço de reinícios; (10) `proxy_pass` sem variável fixa o IP do app e dá 502 depois de recriá-lo.

**Ficou de fora de propósito:** o front como serviço (entra depois no mesmo nginx; o app responde na raiz e, pelo proxy, a API passou para `/api` na Parte 21); HTTPS e certificado automáticos; publicar a imagem em registro; CI que constrói a imagem (feito na Parte 16b); Kubernetes; restauração com o sistema em uso; mudança de código do app (nenhuma foi necessária).

### Logs sem dados pessoais (Parte 15)

**Regra:** dado pessoal nunca em log, em nenhum dos três lugares que o `docker compose logs` mostra e o Docker grava em disco: CPF, RG, nome, e-mail, telefone, endereço, senha (de login, do backup, de recuperação), código de recuperação, texto digitado numa busca e nome de arquivo enviado. Id numérico, contagem, código de resultado, instante e o IP do cliente podem (o IP é mantido de propósito: serve para operar, e o limitador de tentativas já o usa).

**Inventário do que cada log grava.**
- **nginx, acesso.** O formato `combined` da imagem grava a requisição inteira, **com a query string** (`GET /donors?search=<texto>`, onde o administrador digita nome, CPF e RG), o `Referer` e o `User-Agent`. **Vazava (confirmado no compose).** Agora: formato `privacy` em `deploy/nginx/logging.conf`: `$remote_addr [$time_iso8601] "$request_method $log_path $server_protocol" $status $body_bytes_sent $request_time`. `$log_path` é o `$request_uri` cortado no `?` (um `map`). Não é o `$uri` porque, depois do redirecionamento interno do 413, o `$uri` vira `@body_too_large` e o log perderia o caminho. Sem `Referer` e sem `User-Agent` (no front futuro o `Referer` também carregará a query). O `access_log` fica na saída padrão, como na imagem, no nível do `server` (`locations.conf`): um `access_log` a mais no mesmo nível do `http` somaria ao da imagem, não o trocaria.
- **nginx, erro.** A imagem usa `notice` (conferido em `nginx.conf`); fixamos `warn` no `locations.conf`. **Limite conhecido:** o nginx escreve a linha da requisição nos **seus próprios erros**, com a query string e o `Referer`, e não há como esconder isso por configuração. Reproduzido: `client intended to send too large body: ... request: "POST /donors?search=<texto> HTTP/1.1"` (413) e `app could not be resolved ... request: "GET /donors?search=<texto> HTTP/1.1", referrer: "..."` (app fora do ar). Só aparece quando há erro do proxy, nunca numa requisição normal. Não desligamos o `error_log`: é o que avisa que o app caiu. Quem expõe o log fora da máquina deve tratá-lo como dado pessoal.
- **PostgreSQL.** Numa violação de unicidade o servidor escrevia `DETAIL: Key (cpf)=(...) already exists.` e a linha `STATEMENT:`. **Vazava (confirmado: 11 de 12 CPFs de corrida apareceram no log do `db`).** Agora, por parâmetros no `command` do serviço `db` (não por arquivo no volume): `log_error_verbosity=terse` (tira `DETAIL`, `HINT`, `QUERY` e `CONTEXT`), `log_min_error_statement=panic` e `log_parameter_max_length_on_error=0`. Provado na saída real: só o `terse` tirou o CPF, **mas a linha `STATEMENT:` continuou** (ela é controlada por `log_min_error_statement`, não pela verbosidade). O texto do SQL do app só tem `$1, $2...` (sem valores), então hoje não vazava; ficou `panic` por defesa (um literal numa consulta futura vazaria). **O que se perde:** o texto do comando que falhou e o `DETAIL` (qual valor repetiu). Sobra: instante, PID, `ERROR: duplicate key value violates unique constraint "uk_tb_donor_cpf"` (o nome da restrição basta para achar o problema; o SQLSTATE também está no log do app). **Limite conhecido:** a **mensagem** curta de alguns erros cita o valor (por exemplo `invalid input syntax for type bigint: "texto"`, reproduzido com `psql`); `terse` não a tira. Nenhum cenário do app a provocou (o app valida o tipo antes, com 400), mas um bug futuro poderia.
- **App.** Todos os `LOG.*` do código imprimem só contagem, id, caminho, classe da exceção ou texto fixo (`Donors imported (inserted=N, skipped=M)`, `Login succeeded.`, `Password changed (account id=N)`, bloqueio por endereço IP e minutos). Spring, Hibernate, Tomcat, Liquibase e Hikari não gravam valores no `prod`: o `Hibernate` grava só o `SQLState` e o nome da restrição. **Provado no compose** com todos os roteiros (busca, duplicado, corrida, importação inválida, login errado, restauração inválida, CSV e backup, 400 com JSON quebrado, data, enum, tipo e UF inválidos, e 500 com o banco parado): nenhum marcador no log do app. Não houve vazamento no app, então **nenhum código de produção mudou**. O `500` grava o método, o **caminho** (sem query) e a pilha da exceção; a mensagem de exceção não trouxe valor em nenhum cenário. **Limite conhecido:** se uma exceção futura embutir dado digitado na mensagem, ela aparece nessa pilha (o conserto seria logar só a classe, como o `DonorCsvExportService` já faz).
- **Exceção deliberada: o código de primeiro uso.** O `SetupCodeStartupRunner` escreve o código no log do app na subida (é assim que `docker compose logs app` o entrega a quem instala). Uso único: deixa de valer quando o administrador é criado, e o arquivo é apagado. Com `SETUP_CODE` fixo no `.env`, o log só avisa que o código vem da configuração, mas o valor do `.env` e o do código são o **mesmo segredo**; e o log fica no disco do Docker até a rotação (`10m` x `3` arquivos, em `x-logging`).

**Regra de rota (para o futuro):** nenhuma rota pode carregar CPF, RG ou nome no **caminho** da URL (só em query ou corpo). A query não vai ao log de acesso, mas o caminho vai: uma rota como `/donors/52998224725` traria o CPF de volta. Hoje o único valor num caminho é o id numérico.

**Busca fica em `GET ?search=`.** Mudar para `POST` (valor no corpo) tiraria o texto também do histórico do navegador e do `Referer`, mas é decisão de API e não entrou. Fica a recomendação.

**Perfil `test` (H2).** `logging.level.org.hibernate.orm.jdbc.error=OFF` só no `application-test.properties`. O H2 põe os **valores da linha** na mensagem de erro de restrição, e o Hibernate a escreve nesse logger. **O que se perde:** os erros reais de SQL do perfil de testes e da demonstração deixam de aparecer no log (a exceção continua chegando ao teste, ao tratador e à resposta, então um teste que falha ainda mostra a causa). Justificativa: o perfil `test` é para testes e demonstração, o PostgreSQL (`dev`/`prod`) mantém o logger, e a alternativa (filtrar só a linha) pede código novo de log.

**O que o teste cobre e o que só os roteiros cobrem.** `DonorLogPrivacyTest` (2 testes) procura CPF, nome e RG conhecidos em **toda a saída** (Spring, Hibernate, Tomcat e os `LOG.*`) num fluxo de criar, buscar por cada valor (listagem e `/donors/ids`), duplicar, corrida de CPF (checagem prévia "cega" por um *spy*, como em `DonorResourceCpfRaceTest`), editar com CPF alheio e JSON quebrado com CPF. O login errado, a importação e a exportação do backup já têm teste próprio de log (`LoginApiTest`, `DonorImportApiTest` I-13, `BackupExportApiTest`); a restauração só tem os roteiros. O JUnit **não alcança** o nginx nem o PostgreSQL: são configuração, e a prova deles são os roteiros L-1 a L-10 da descrição do PR (antes e depois, no compose de teste). Um erro nas duas configurações não derruba nenhum teste.

**Limites que sobraram.** (1) `error_log` do nginx cita a requisição com a query e o `Referer` nos erros do próprio proxy. (2) Mensagens curtas do PostgreSQL que citam um valor (`invalid input syntax...`). (3) Mensagem de exceção inesperada na pilha do 500. (4) O endereço `?search=` é dado pessoal **fora** do log: histórico do navegador, e o `Referer` que o navegador mandar a outro site. (5) O IP do cliente está no log de acesso. (6) O código de primeiro uso está no log do app. (7) A restauração com **CPF inválido dentro do arquivo** não foi exercitada no compose (exige fabricar um arquivo cifrado válido); o log da restauração só tem contagens, e o `BackupRestoreService` descarta o erro do banco de propósito.

### Coleção do Postman (Parte 16a)

A coleção da API fica em `docs/postman/donor-registry.postman_collection.json` (formato v2.1), com o guia de uso em `docs/postman/README.md`.

- **Sem arquivo de *environment*:** `host` e `donorId` são variáveis da coleção, e o `.gitignore` bloqueia `*.postman_environment.json`, que costuma guardar endereços e segredos.
- **Só dados fictícios,** sem cookie, token, resposta salva nem identificador da conta de quem exportou.
- **CSRF:** um script de pré-requisição copia o cookie `XSRF-TOKEN` para o cabeçalho `X-XSRF-TOKEN`, sem escrevê-lo no console.
- **"Validation cases"** guarda dois comportamentos aceitos que podem surpreender: nome com `%` e `!` (201) e RG só com espaço, gravado como nulo (200).
- **Restauração:** o corpo binário é montado por `docs/postman/build-restore-body.py`, que pede a senha sem eco e não sobrescreve arquivo.
- **Manutenção:** rota nova ou alterada atualiza a coleção na mesma parte. Nada no CI confere isso.

### Arrumação (Parte 16b)

- **CI da imagem:** job `docker-image`, separado do `build-and-test` e sem publicar nada: `docker build` do `backend/`, `docker compose config` com os três `.env` de exemplo (senha falsa numa cópia temporária) e `nginx -t`. Roda em todo PR. **Não pega:** app que não sobe, healthcheck, permissões em execução nem o `https.conf.example`.
- **Conferência de logs:** `deploy/scripts/check-logs.sh` busca texto literal e a forma codificada de URL; não traz valores dentro dele nem os imprime. Log vazio é erro (saída 2), para não passar por "limpo". O nome com acento depende do locale para ignorar maiúsculas.
- **Ordem de `errors`:** o validador não garante ordem. A resposta de validação vem por campo e depois por mensagem; na restauração de backup, por mensagem dentro de cada doador.
- **Console do H2:** removido (era só do perfil `test` e pedia exceções de CSRF e de cabeçalhos). O H2 continua no perfil `test`.
- **Dependabot:** semanal, só abre PRs. Ficam à mão os majors do PostgreSQL (o volume não é compatível) e do Java, e o minor e o major do nginx.

### Liquibase organizado (Parte 16c)
- **Ordem:** as tabelas primeiro (`001` doador, `002` endereço, `003` conta, `004` configurações, `005` logo) e os dados de exemplo por último (`006` doadores, `007` endereços). Um arquivo, um changeSet, `id` igual ao nome do arquivo. Sem baseline único. O antigo `006` (`recovery_code_hash`) entrou na criação da tabela de conta. A ordem das colunas segue a convenção da seção 7.
- **`CHECK` nos enums do doador:** `ck_tb_donor_gender`, `ck_tb_donor_marital_status` e `ck_tb_donor_blood_type`, em SQL puro no `001`. Nulo passa, então os campos opcionais continuam opcionais. Sem eles, um código gravado por fora quebraria a exportação CSV, que converte o código em descrição. **Valor novo num desses enums exige mudar a lista no banco** (com changeSet novo); `DonorEnumColumnsTest` falha se esquecerem.
- **Recriar o banco:** até a tag `v0.1.0`, mudar changeSets exigia apagar o banco; desde ela, changeSets aplicados estão congelados. Os dados passam pelo backup criptografado (Parte 13), que não depende dos ids do Liquibase.

### Pacote `donor` (Parte 16d)
- O código do doador saiu da raiz e foi para `donor` (`dto`, `entities`, `repositories`, `resources`, `services`), como os outros pacotes por funcionalidade. Refatoração pura.
- **Na raiz** ficam `config`, `resources.exceptions` (handler global e respostas genéricas), `services.exceptions` (`MultipartNotAcceptedException`, `NullCharacterException`, `RequestBodyTooLargeException`, lançadas pelo `config`) e a aplicação. O `SetupCodeError` também fica: é da autenticação, mas estende o `StandardError`, e o `auth` não referencia a raiz.
- **Dependências:** `donor` não referencia `auth`, `backup`, `settings` nem `report` (`DonorPackageIndependenceTest`). `backup` e `report` usam o `donor`.
- **Nomes de pacote em texto:** as consultas `SELECT new ...` do `DonorRepository` citam o pacote dos DTOs; o compilador não confere, só a subida e os testes.

### Ambientes testados e limite de memória (Parte 18)

**LXC do Proxmox (24/12/2026).** Proxmox VE 9.3.1, kernel 7.0.14-35-pve; LXC não privilegiado, Debian 13 (template 13.6), `nesting=1` e `keyctl=1`; Docker 29.10.2, Compose v5.8.1, buildx v0.39.1; 2 núcleos, 3 GB de RAM, 1 GB de swap, 16 GB de disco. Build em 61 s; três serviços `healthy` em 120 s, com os downloads (`db` 5,9 s, `app` 16,5 s). Pico no build: 573 MB de processos (3048 MB com o cache do kernel; swap 70 MB). Em repouso com `320m`: 459 MB usados e 70 MB de swap; `app` 316/320 MiB, `db` 44 MiB, `proxy` 5,7 MiB. Disco: 3,5 de 16 GB (imagens 1,37 GB, volumes 48 MB, cache de build 1,65 GB). Acesso de outra máquina da rede privada, backup e restauração (1 doador, CSV idêntico) e reboot (voltou em cerca de 1 minuto, com os dados; sessão caiu com 401 e o login funcionou). Limite de memória: com `320m`, até 165 MiB de swap e 845 batidas no limite depois do backup, sem OOM; com `512m`, 392 MiB e zero swap (testado só o backup). **Não testado:** 2 GB de RAM e 8 GB de disco, VPS com certificado Let's Encrypt, Windows.

**Medição de memória sem swap.** Feita num notebook com 12 CPUs, num projeto de compose isolado. Método, para repetir:

- Um arquivo de override (fora do repositório) define, no serviço `app`, `memswap_limit` igual a `APP_MEM_LIMIT` e, nas rodadas de 2 CPUs, `cpus: "2"`. Prova: `Memory` igual a `MemorySwap` no `docker inspect` e `memory.swap.max` igual a `0`.
- Cada rodada começa de volumes vazios: subir; criar o administrador; importar 20 000 doadores fictícios por CSV; 10 logins simultâneos, cada um de um contêiner com IP próprio, passando pelo proxy (do mesmo IP eles seriam enfileirados); exportar o CSV; exportar o backup; `down -v`; subir de novo e restaurar.
- Amostragem de `anon` (`memory.stat` do cgroup, lido do host) a cada 1 s nas rodadas de 12 CPUs e a cada 0,1 s nas de 2 CPUs. Nas mortes por kill vale o `anon-rss` do log do kernel, porque a amostra pode perder o salto final. O reinício zera o `OOMKilled` e os contadores do cgroup.

| CPUs / heap / limite | Resultado | Onde falhou | `anon` sem carga, threads | Pico de `anon` | `memory.peak` |
|---|---|---|---|---|---|
| 12 / 65% / `320m` | OOM do kernel | na subida | não subiu | cerca de 317 MiB | 320 MiB |
| 12 / 65% / `384m` | OOM do kernel | importação | não registrado | 381,4 MiB | 384 MiB |
| 12 / 65% / `512m` | OOM do kernel | 10 logins | não registrado | 508,8 MiB | 512 MiB |
| 2 / 65% / `320m` | OOM do kernel | na subida | não subiu | 317,8 MiB | 320 MiB |
| 2 / 65% / `512m` | OOM do kernel | 10 logins | 346,8 MiB, 30 | 508,8 MiB | 497,7 MiB |
| 2 / 65% / `768m` | passou tudo | | 350,0 MiB, 30 | 645,3 MiB | 686,9 MiB |
| 2 / 50% / `512m` | `OutOfMemoryError` do Java | 10 logins | 355,7 MiB, 30 | 467,4 MiB | 505,6 MiB |

Swap foi 0 em todas. Na rodada que passou: importação em 4,1 s, 10 logins com 204 (o mais lento em 0,9 s), CSV em 0,5 s, backup em 0,4 s, restauração em 2,1 s, sem OOM nem reinício.

**Decisão.** O padrão passou de `320m` para `768m` (substitui o da Parte 14). Pela regra definida antes de medir (limite de pelo menos 1,25 vez o pico), nenhum valor testado servia: `768m` tem 19% de folga. O Diego aceitou como **exceção**. Mudar o `MaxRAMPercentage` foi descartado: com 50% em `512m` o heap acabou nos 10 logins (`OutOfMemoryError`), e o consumo sem carga não caiu.

**Medições antigas.** O "passa com `256m`" da Parte 14 rodou com swap disponível (o compose não limita o swap). Sem swap, `320m` não sobe.

**Achado para a Parte 19.** O login limita tentativas **por endereço** (de propósito, para ninguém trancar o administrador), mas não limita a **concorrência** do hash de senha: cada Argon2id usa uns 19 MiB, dentro do heap, e endereços diferentes rodam em paralelo. A correção é um limite de concorrência, não de tentativas. A rodada de `512m` com 50% falhou por isso, com `OutOfMemoryError` de heap. A recuperação por código usa o mesmo tipo de limitador por endereço (não medido).

**Não medido.** Exportação, backup e restauração abaixo de `768m`; em qual passo ocorreu o pico de `768m`; mais de 10 logins simultâneos; qualquer limite com swap por este método.

**Ressalvas.** `cpus: "2"` é cota de CPU, não núcleos reais (o `nproc` continua em 12). 10 logins de IPs diferentes são o pior caso testado, não o uso normal.

### Limite de hashes de senha em paralelo (Parte 19)

**Problema.** O login e a recuperação limitam tentativas falhas por endereço, mas não quantos Argon2id rodam ao mesmo tempo. Cada um usa cerca de 19 MiB do heap, e endereços diferentes rodam em paralelo.

**Desenho.**

- Um semáforo justo (ordem de chegada) no `PasswordHasher`, o único ponto que faz hash e verificação de senha: **2 vagas** e **3 s** de espera, em `app.password-hash.max-concurrent` e `app.password-hash.max-wait`. A espera leva unidade (`3s`); um número sem unidade vale milissegundos. Menos de 1 vaga, ou espera zero ou negativa, impede o app de subir. O `compose.yaml` não repassa essas propriedades: no Docker valem os padrões.
- A vaga é pega só em volta do algoritmo. Senha ausente, vazia ou grande demais e hash ausente ou ilegível continuam recusados na hora. O usuário inexistente (hash isca) disputa vaga como o existente.
- Sem vaga, ou com a thread interrompida: **503** `StandardError` "Servidor ocupado", com `Retry-After` (3 no padrão), no login, na troca de senha, na recuperação e na criação do administrador. No máximo um aviso no log a cada 10 s, com o número de recusas desde o anterior, sem dado de quem pediu; recusas do fim de uma rajada só aparecem no aviso seguinte.
- **Não conta como tentativa falha:** a exceção sai antes da contagem. Senão, uma enxurrada bloquearia o administrador. Nada é gravado, e o código de configuração e o de recuperação continuam valendo.
- O comando `reset-admin` é outro processo, com uma thread só: não disputa vaga com o servidor. A derivação de chave do backup tem o próprio limite.
- **Os 3 s valem por hash, não por requisição:** a recuperação faz três (até 9 s de espera); a troca de senha e a criação do administrador, dois (até 6 s).

**Limitação conhecida.** Pedidos do **mesmo endereço** fazem fila no `synchronized` do limitador de tentativas antes de disputar a vaga. Com o servidor ocupado, cada um espera até 3 s na sua vez, então o enésimo pode esperar perto de N × 3 s, segurando uma thread do Tomcat (no login e na recuperação; na troca de senha a fila é a do limitador da conta). Muitos pedidos de um endereço podem assim prender muitas threads. O limitador não foi mudado. A [Parte 20](#limite-por-endereço-no-proxy-parte-20) limita no nginx quantos pedidos de um endereço chegam ao app (só para quem usa o nginx do projeto).

**Medição** (25/12/2026). Mesmo método da Parte 18, com 2 CPUs de cota, heap de 65% e sem swap, e com ondas de 30 e 60 logins depois dos 10. Para o gerador de carga não esgotar a memória do notebook, os contêineres dos logins são criados um a um e disparam no mesmo instante. Uma rodada por configuração.

| Rodada / limite de memória | Limite de hashes | Resultado | `anon` sem carga | Pico de `anon` | `memory.peak` | Limite ÷ pico |
|---|---|---|---|---|---|---|
| Parte 18 / `512m` | não havia | OOM do kernel nos 10 logins | 346,8 MiB | 508,8 MiB | 497,7 MiB | 1,01 |
| Parte 18 / `768m` | não havia | passou tudo | 350,0 MiB | 645,3 MiB | 686,9 MiB | 1,19 |
| Parte 19 / `512m` | 2 vagas, 3 s | OOM do kernel nos 30 logins | 348,1 MiB | 508,0 MiB (no kill) | 512,0 MiB | 1,01 |
| Parte 19 / `768m` | 2 vagas, 3 s | passou tudo | 358,6 MiB | 679,0 MiB | 768,2 MiB | 1,13 |

| Onda de logins simultâneos (Parte 19) | `512m` | `768m` |
|---|---|---|
| 10 | 10 × 204 em 0,43 s | 10 × 204 em 0,53 s |
| 30 | 30 × 502 (app morto) | 30 × 204 em 1,19 s |
| 60 | não rodou | 60 × 204 em 2,53 s |

Na rodada de `768m`: importação em 4,1 s, CSV em 0,3 s, backup em 0,4 s, restauração em 2,0 s; sem OOM nem reinício, e o app saudável depois das ondas. O contêiner bateu no limite 204 vezes (`memory.events`, `max`).

**O que a medição mostra e o que não mostra.**

- O `512m` falhou mesmo com o limite de 2 vagas.
- **Nenhum 503 apareceu**, nem com 60 logins: a recusa por ocupado está provada só pelos testes automatizados.
- **Não dá para dizer quanta memória o limite economiza:** os cenários são diferentes (a Parte 19 é mais pesada) e houve uma rodada por configuração.
- `384m` não rodou.

**Decisão.** O padrão continua `768m`, por decisão de projeto, com folga de **13%** sobre o pico medido (limite 1,13 vez o pico). A regra dos 25% não foi alcançada em nenhum valor testado. **Hipótese, sem dados de GC:** o pico de `anon` cresce com o limite, porque o heap enche até 65% dele e há cerca de 175 a 180 MiB fora do heap. Se ela valer, a folga de 25% só apareceria perto de 1,2 GiB, o que não foi testado.

**Contexto.** Dez ou mais logins no mesmo instante são uma enxurrada, não o uso normal: o sistema é para uma equipe pequena. Sem carga o app usa cerca de 350 MiB; o consumo em uso normal não foi medido.

### Limite por endereço no proxy (Parte 20)

**Problema.** A "limitação conhecida" da Parte 19: um só endereço podia mandar muitos pedidos de senha ao mesmo tempo e prender threads do Tomcat.

**Desenho.** Só configuração do nginx; o Java não mudou.

- Nas cinco rotas que recebem senha ou código (`/auth/login`, `/auth/recovery`, `/auth/password`, `/setup/admin`, `/setup/code/verify`): `limit_req` de 30 por minuto com `burst=10 nodelay` e `limit_conn` de 4, por endereço. Zonas de 10 MB em `deploy/nginx/rate-limit.conf`, um arquivo próprio porque só podem ser declaradas no contexto `http`.
- **Valores.** Uma pessoa faz poucos pedidos de senha por minuto; um laço de força bruta passa de 11 na primeira rajada. Os 4 simultâneos são pouco perto das 200 threads do Tomcat.
- **429** no formato `StandardError`, com `Retry-After: 2` (o tempo de uma ficha da taxa). Os dois `error_page` (413 e 429) ficam no nível do servidor: um `error_page` dentro de um `location` descarta os herdados. O 429 do próprio app passa sem mudança.
- **Fora do limite:** `/setup/restore` (recebe o código) e `/backup/export` (recebe senha), que já têm limite no app, e todo o resto.

**O que não protege.**

- Outro proxy na frente ou no lugar do nginx do projeto.
- Muitos endereços: cerca de 50, com 4 pedidos cada, somam as 200 threads (conta, não medida).
- IPv6 conta por endereço inteiro; o limitador do app agrupa por /64.
- **O efeito sobre as threads não foi medido.** O teste mostra que o `limit_conn` recusa o 5º pedido simultâneo. Como o nginx recebe o corpo inteiro antes de chamar o app, os pedidos abertos do teste nem chegaram ao Tomcat.
- **Log.** Cada recusa gera uma linha `warn` com o endereço, a linha da requisição e o `Referer`. Nessas rotas não há query string, mas o `Referer` de um front futuro pode ter a busca (o mesmo limite do `error_log`, em "Logs sem dados pessoais").

**Testes** (26/12/2026, stack isolado, dados fictícios, clientes em contêineres separados).

| Rajada de 20 pedidos seguidos | Resposta do app | 429 do app | 429 do proxy |
|---|---|---|---|
| `/setup/code/verify` | 4 × 403 | 7 | 9 |
| `/setup/admin` | 4 × 403 | 7 | 9 |
| `/auth/login` | 4 × 401 | 7 | 9 |
| `/auth/recovery` | 4 × 403 | 7 | 9 |
| `/auth/password` (com login) | 4 × 400 | 7 | 9 |

Passam 11 ao app, e o app bloqueia o endereço no 5º erro: por isso há dois 429 diferentes.

- Enquanto um endereço estava limitado, outro recebeu 401.
- 100 `GET` seguidos em `/setup/status`, `/donors` e `/settings`: 100 × 200 em cada.
- Com 3 pedidos abertos, o 4º recebeu 401; com 4 abertos, o 5º recebeu o 429 do proxy, e outro endereço, 401.
- Corpo acima de 6 MB em `/auth/login` e `/donors`: 413 em JSON.
- Criação do administrador, login, troca de senha, recuperação, exportação e restauração de um backup pequeno: funcionaram.
- `/setup/restore`: 15 pedidos com código errado deram 4 × 403, 11 × 429 do app e nenhum do proxy. Um corpo de 16 MB inválido chegou ao app (400); acima de 17 MB, 413. **Um backup real desse tamanho não foi testado.** Entre 16 e 17 MB quem responde 413 é o app.
- Variantes do caminho: `/auth/%6Cogin` e `/auth//login` contam no limite; `/auth/login/`, `/auth/login;x` e `/AUTH/login` são recusadas pelo app (403 ou 400).
- **Endereço do cliente:** um celular no Wi-Fi acessando o proxy pela porta publicada apareceu no access log com o endereço dele, não o do gateway do Docker. Feito num notebook Linux; outros ambientes (LXC, VPS, Windows) e IPv6 não foram testados.
- `https.conf.example`: `nginx -t` com certificado autoassinado. O limite em HTTPS e HTTP/2 não foi testado.

### API sob `/api` (Parte 21)

**Problema.** O front terá páginas com os mesmos nomes das rotas (`/donors`), na mesma origem. O nginx não saberia se o pedido é da página ou da API.

**Alternativas.**

- **O nginx tira o prefixo (escolhida).** Nenhum Java muda, e é o que a "Topologia" da Parte 7.3 já previa.
- **`server.servlet.context-path=/api` no app.** O `Location` e o `path` dos erros sairiam certos e a URL seria a mesma com e sem proxy. Descartada: o `BodySizeLimitFilter` compara `getRequestURI()` com `POST /setup/restore`, `POST /donors/import` e `PUT /settings/logo`, que deixariam de casar; o MockMvc não aplica o prefixo sozinho, então os testes poderiam continuar verdes; e o healthcheck e o cookie de sessão mudariam.
- **Renomear as páginas do front.** Deixaria o endereço que a pessoa vê preso aos nomes da API.

**Como ficou** (`deploy/nginx/locations.conf`).

- Só `/api/...` chega ao app, por `rewrite ^/api(/.*)$ $1 break` e `proxy_pass` por variável. O `set $backend` vem antes do `rewrite`, porque o `break` também impede um `set` posterior.
- O limite por endereço da Parte 20 (mesmas zonas e valores) e os 17 MB do restore valem nas rotas sob `/api/`.
- O resto, inclusive `/api` sem barra, recebe `404` em JSON do próprio nginx. **Provisório até a Parte 22**, que põe o front em `/`.
- **Fim do acesso sem prefixo:** dois caminhos para o mesmo app permitiriam contornar o limite. É uma mudança incompatível.
- A query string é mantida. O **caminho** é repassado normalizado pelo nginx (`%XX` decodificado, `//` e `..` resolvidos), não mais como o cliente escreveu: o app recebe o mesmo caminho que o limite avaliou.
- **`Location`:** o `proxy_redirect` devolve o `/api` e a porta. A porta já se perdia antes desta parte (o app assume 80 ou 443 a partir do `X-Forwarded-Proto`).
- O healthcheck do app continua em `/setup/status`, direto no app.

**Limites conhecidos.**

- O `path` dos erros do app e do 429 do proxy sai **sem** `/api`.
- O app rodado direto (`./mvnw`) continua sem prefixo, e a coleção do Postman só funciona pelo proxy.

**Testes** (28/12/2026, stack isolado, dados fictícios).

- Pelo prefixo: estado, código, criação do administrador, login, busca com filtro, cadastro, edição, exclusão, relatório, exportação e importação de CSV, logo, dados da entidade, backup e restauração (2 doadores). CSV e backup chegaram com `Content-Type` e `Content-Disposition`.
- Sem prefixo (`/setup/status`, `/auth/login`, `/donors`, `/setup/admin`, `/api`, `/`): 404 do nginx; 20 `POST /auth/login` deram 20 × 404 do nginx.
- Limite, rajada de 20 nas cinco rotas: 4 respostas do app, 7 × 429 do app e 9 × 429 do proxy em cada uma, como na Parte 20. Outro endereço não foi afetado; com 3 pedidos abertos o 4º passou, com 4 o 5º recebeu 429. 100 `GET` em `/api/setup/status`, `/api/donors` e `/api/settings`: 100 × 200. 15 restaurações com código errado: 4 × 403 e 11 × 429 do app, nenhum do proxy.
- Corpos: 7 MB em `/api/auth/login` e `/api/donors`, 413 do proxy; no restore, 16 MB inválidos chegam ao app (400), 16,5 MB dão 413 do app e acima de 17 MB, 413 do proxy (também sem `Content-Length`).
- HTTPS com certificado autoassinado: a mesma cadeia (sem a restauração), `Location` com `https`, também em HTTP/2.
- Logs do proxy sem query string.

| Caminho (20 `POST`) | Quem respondeu |
|---|---|
| `/api/auth/login`, `/api/auth/%6Cogin`, `/api/auth/%6cogin`, `/api/auth%2Flogin`, `/api//auth/login`, `//api/auth/login`, `/api/auth/./login`, `/api/donors/../auth/login`, `/api/auth/login/../login` | app 4 × 401 e 7 × 429; proxy 9 × 429 (**contam no limite**) |
| `/api/auth/login/`, `/api/api/auth/login`, `/api/AUTH/login`, `/api/auth/login%3F`, `%20`, `%09` | app, 403 (sem token CSRF); com login e token, 404: não há rota |
| `/api/auth/login;x=1`, `%3Bx=1`, `/api/auth/%256Cogin`, `/api/auth%5Clogin` | app, 400 |
| `/api/auth/login%00` | nginx, 400 |
| `/API/auth/login`, `/api/../auth/login` | nginx, 404 |

**Não testado:** certificado real, outro proxy na frente, o exemplo do Caddy, Windows, LXC, VPS, IPv6 e a coleção dentro do Postman (só as URLs dela foram chamadas).

### Base do front-end (Parte 22)

**Problema.** Pôr o front no ar na mesma origem da API (sem CORS), sem um serviço a mais para operar e sem carregar nada de fora.

**Alternativas.**

- **O `dist` dentro da imagem do proxy (escolhida).** Um `Dockerfile` de duas etapas em `frontend/`: o Node constrói, o nginx serve. O compose continua com três serviços, e front e proxy são atualizados juntos.
- **Front como serviço separado do compose.** Seria um segundo servidor web atrás do primeiro, só para arquivos estáticos.
- **Volume com o `dist` montado no nginx.** Exigiria Node na máquina de quem instala, ou um passo antes do `up`.
- **Fontes do Google Fonts.** Cada acesso contaria a um terceiro o endereço de quem usa o sistema, e a CSP teria de liberar outro domínio. As fontes vêm dos pacotes `@fontsource/*` (só o subconjunto latino, `woff2`, nos pesos dos protótipos).

**Como ficou.**

- `location /` entrega o arquivo ou o `index.html` (rotas da página), com `Cache-Control: no-cache`. `location /assets/` dá `404` no que não existe e cache `immutable` no que existe.
- Os cabeçalhos estão em `deploy/nginx/front-headers.conf`, incluído nas duas `location`: no `server`, as da API os herdariam e repetiriam os do app.
- Só `GET` e `HEAD`; o resto recebe `405`.
- A versão do nginx vive no `frontend/Dockerfile`; o CI roda `nginx -t` dentro da imagem que acabou de construir.
- Na página, qualquer `5xx` conta como servidor fora do ar: com o app parado, o proxy responde `502`, não há erro de rede.

**Não suportado:** hospedar o front em outro lugar (motivos em [`DOCKER.md`](DOCKER.md#hospedar-o-front-em-outro-lugar-não-é-suportado)).

**Testes** (29/12/2026, stack isolado, dados fictícios).

- `/` e `/donors`: `200` com o `index.html`, os cabeçalhos e `no-cache`. Arquivo de `/assets/`: `immutable`. `/assets/nao-existe.js`: `404`. `/api`: `404` em JSON. `POST`, `PUT`, `DELETE` e `OPTIONS` fora de `/api/`: `405`.
- A página, num Chrome sem janela: os dois estados (antes e depois de criar o administrador), "Servidor fora do ar" com o app parado e "Resposta inesperada" com o proxy devolvendo HTML; nenhum pedido a outro endereço e nenhum bloqueio da CSP.
- API: login, busca, cadastro e prefixo como na Parte 21; 20 `POST /api/auth/login`: 4 × 401 e 7 × 429 do app e 9 × 429 do proxy. O resto da bateria da Parte 21 não foi repetido.
- Os caminhos sem prefixo agora caem no front: `GET` recebe a página e `POST` recebe `405` (antes, `404`). Nada chega ao app.
- `lint`, `typecheck`, testes, `build` e `npm run dev` em Node 26.15.1 e 24.24.0.

**Não testado:** Firefox e outros navegadores, Windows, macOS, certificado real e front hospedado em outro lugar.

### Primeiro acesso: o código de configuração (Parte 23)

**Problema.** A primeira tela de uma instalação nova pede o código de configuração. Toda tentativa que o servidor recebe e não é o código conta para o bloqueio, inclusive um campo vazio, e o contador é um só para todos.

**Alternativas.**

- **Roteador (`react-router`, escolhido) ou um estado que troca de tela.** Sem roteador não há endereço por tela (`/setup`, depois `/donors`), nem recarregar e voltar. O `wouter` é menor (+5,7 kB de JS contra +38,6 kB), mas a licença dele, Unlicense, está fora da lista do projeto.
- **Mostrar a mensagem do servidor ou redigir no front (escolhido).** A tela escreve o texto a partir do status, de `attemptsLeft` e do `Retry-After`: mudar a redação do servidor não muda a tela. A única exceção é distinguir os dois `429`, o da trava e o do proxy, pelo campo `error`; os dois textos ficam só em `src/api/serverErrors.ts`, e um teste os compara com o `ResourceExceptionHandler` e o `locations.conf`.
- **Validar o formato no front (escolhido) ou deixar o servidor decidir.** Uma digitação incompleta gastaria uma das 5 tentativas. O alfabeto e o tamanho ficam em `src/features/setup/setupCode.ts`, e um teste os compara com o `SetupCode.java`.

**Como ficou.**

- `/` consulta o status e leva a `/setup` ou mostra o aviso de sistema já configurado; outro endereço é "Página não encontrada".
- O código aceito (`204`) fica só em memória (`SetupCodeProvider`), para a Parte 24 o enviar de novo em `/api/setup/admin`. **Recarregar a página o apaga**, e a pessoa digita de novo.
- No `404` a tela mostra "O sistema já foi configurado" com um link para `/`, sem redirecionar sozinha: sem código carregado, o status ainda pede a configuração.
- As rotas `/setup/*` são públicas e isentas de CSRF: a tela não usa token.
- Os testes da tela usam `jsdom` só nos arquivos que precisam dele; os de função pura rodam em Node.

**Protótipo × backend.**

- "Restam 3" e "5 minutos" são exemplos: a tela usa o valor do servidor, e a trava dobra até 1 hora. O bloqueio vem já na quinta tentativa errada.
- "Reiniciar o sistema também libera o campo": libera no servidor, mas a tela aberta continua contando. O texto ganhou "depois, recarregue a página".
- "O código também fica salvo no `setup-code.txt`": só quando o sistema gera o código; com `SETUP_CODE`, o arquivo não existe. No Docker ele fica dentro do contêiner, e a ajuda traz o comando.
- A ajuda passou a dizer quais caracteres o `SETUP_CODE` não aceita e que um valor inválido impede o sistema de subir.
- O código do quadro de exemplo virou `XXXX-XXXX`.

**Testes** (29/12/2026, stack isolado, dados fictícios, Chrome sem janela).

- Erradas: `403` com 4, 3, 2 e 1; a quinta, `429` com `Retry-After: 300`. Depois de recarregar, o código certo ainda recebeu `429`; passados os 5 minutos, o campo voltou sem enviar nada.
- Código certo: `204` com e sem hífen, em maiúsculas e minúsculas. Depois dele, `localStorage` e `sessionStorage` vazios; só o cookie `XSRF-TOKEN`; o código em nenhum endereço nem no console.
- Formato errado: nenhum pedido ao servidor.
- Limite do proxy: 11 × `204` e 5 × `429` numa rajada de 16; a tela mostrou o texto do proxy.
- App parado (`502`) e HTML no lugar de JSON: a tela avisou e continuou de pé. Administrador criado por fora: a aba aberta recebeu `404`, e `/setup` passou a levar a `/`.
- CSP: nenhuma violação. O Chrome anota no console, como erro, toda resposta `403`, `404`, `429` e `502`; não houve erro da página.
- O navegador achou o que o `jsdom` não mostrava: o botão desabilitado durante o envio perde o foco, e ele só voltava ao campo no `403`. Agora volta em todos os avisos.
- O código não apareceu nos logs do proxy, do app nem do banco.
- Em 320 px de largura, sem rolagem horizontal da página.

**Não testado:** Firefox, Safari, Windows, macOS, celular, leitor de tela e certificado real.

### Criar o usuário e o código de recuperação (Parte 24)

**Problema.** Depois do código de configuração, criar a única conta e entregar o código de recuperação, que o servidor mostra uma vez. Depois do `201`, o status passa a dizer que não há nada a configurar, e uma resposta perdida não desfaz a conta.

**Alternativas.**

- **Passos trocados por estado em `/setup` (escolhido) ou uma rota por passo.** Com rotas, o "voltar" reabriria um formulário usado, e a tela do código teria um endereço no histórico.
- **Mostrar as mensagens do servidor por campo (escolhido) ou repetir as regras no front.** Falhar numa regra não conta como tentativa nem gasta o código, então não há o que poupar. No front ficam só os números das dicas, comparados com o Java por um teste.
- **Num resultado ambíguo, dizer que não foi possível confirmar (escolhido) ou que falhou.** "Falhou, tente de novo" seria falso quando a conta foi criada. O `fetch` dá o mesmo erro para conexão recusada e conexão que caiu no meio; só o navegador sem rede (`navigator.onLine`) conta como "nada foi enviado".

**Como ficou.**

- O `SetupCodeProvider`, acima das rotas, guarda o desfecho (código, ilegível, ambíguo). A `/setup` olha o desfecho antes do status, e `/` devolve a `/setup` enquanto ele existir.
- Na tela a conta se chama "usuário"; no código, na API e nos documentos técnicos continua "administrador".
- `src/api/` tem o módulo central: `request.ts` (prefixo `/api`, tempo limite, leitura do corpo) e `setupErrors.ts` (erros das rotas `/setup/*`).
- Só o `503` com `error: "Servidor ocupado"` conta como "nada foi gravado"; outro `503` é ambíguo.
- **Tempo limite de 30 s** neste pedido (os outros seguem em 10 s). Medido: cerca de 0,23 s sozinho e 0,35 s com 4 ao mesmo tempo. O servidor faz dois hashes e pode esperar 3 s por uma vaga em cada um; o proxy corta em 60 s.
- O aviso ao sair (`beforeunload`) só existe com o código na tela e a caixa desmarcada. É a caixa genérica do navegador, e celulares costumam ignorá-la.
- "Em construção" virou um componente (`UnderConstruction`), usado hoje pelo aviso do login.

**Protótipo × backend.**

- A senha mínima é 15, não 8.
- O código de recuperação é `XXXX-XXXX-XXXX-XXXX`, não seis palavras.
- "Gerar outro em Configurações": a tela 3 prometia gerar outro código, e a rota não existe. Fica para a Parte 28; hoje o texto aponta o `reset-admin`.
- "Sem depender de ninguém" saiu: naquela parte ainda não havia tela de recuperar a senha.
- O protótipo trazia o usuário preenchido e não tinha dica de usuário nem botão de mostrar senha.
- Só o lado "começar do zero"; o subtítulo é provisório até a Parte 27.

**Testes** (30/12/2026, stack isolado, dados fictícios, Chrome sem janela).

- Senhas diferentes: nenhum pedido. Seis falhas de regra e, depois, um código errado pela API: `403` com 4 tentativas restantes.
- O código mostrado redefiniu a senha em `/auth/recovery` (`200`), e o login com a nova funcionou (`204`).
- Recarregar nos passos 1 e 2 volta ao 1; no passo 3, depois do aviso, cai em `/` sem o código.
- Cópia: conferida na área de transferência; em `http://` fora do `localhost`, a tela explica como copiar à mão. PDF da impressão: título, código e instruções, sem botões, caixa nem marca.
- Trava: `429` e campos desabilitados. Limite do proxy: `429` sem travar. Conta criada por fora: `404`.
- **App pausado no envio:** a tela deu o resultado ambíguo aos 30 s e, ao retomar o app, **a conta tinha sido criada**.
- **App parado:** logo após o `stop`, o proxy ainda tentava o endereço antigo, a tela desistiu aos 30 s e nada foi criado; depois de o proxy esquecer o endereço, `502` na hora. Os dois dão o resultado ambíguo.
- CSP: nenhuma violação e nenhum erro da página (o Chrome anota as respostas `400`, `404`, `429` e `502`).
- Senha, código de recuperação e código de configuração: nenhuma ocorrência nos logs dos três serviços.

**Não testado:** Firefox, Safari, Windows, macOS, celular, leitor de tela, certificado real, impressora de verdade e um `503` real (o teste usa uma resposta escrita a partir do `ResourceExceptionHandler`).

### Login e recuperar senha (Parte 25)

**Problema.** Quem já tem conta só entrava pela API. Faltavam entrar (tela 4) e trocar a senha com o código de recuperação (tela 5). O front não tem como ler o cookie de sessão (`HttpOnly`), não há rota "quem sou eu", e a recuperação devolve um código novo que aparece uma única vez.

**Alternativas.**

- **Login e recuperação na mesma parte (escolhido) ou em duas.** As duas usam as mesmas peças (olhinho, trava, limites, passo do código), e separá-las só adiaria o teste do caminho inteiro.
- **Saber se há sessão perguntando a uma rota protegida (escolhido) ou guardando um sinal no front.** Um sinal guardado continuaria dizendo "logado" depois de 30 minutos parado, de uma senha trocada ou de um reinício do servidor, e não sobrevive a uma recarga sem ir para o armazenamento do navegador. A rota é `GET /api/settings`: duas consultas pequenas, sem dado de doador, e o front ignora o corpo. Ela renova os 30 minutos de inatividade (não as 8 horas).
- **O código novo acima das rotas (escolhido) ou no estado da tela.** Na tela ele se perderia com o "voltar", com um redirecionamento ou se a pessoa saísse do formulário antes de a resposta chegar. O mecanismo da Parte 24 virou um componente comum (`PendingOutcome`).
- **Num resultado ambíguo, explicar o que pode ter acontecido (escolhido) ou dizer que falhou.** "Falhou, tente de novo" é falso quando a senha já mudou.
- **Conferir o formato do código antes de enviar (escolhido) ou enviar qualquer texto.** Um código malformado gasta tentativa no servidor. O front só confere, com a mesma leitura de `RecoveryCode.parse`, e envia como foi digitado; um teste compara as constantes e as regras com o Java. Comparado também com o `parse` compilado, um caractere Unicode do plano básico por vez: nenhuma diferença.

**Como ficou.**

- `/` decide: sem usuário, `/setup`; sem sessão, `/login`; com sessão, a tela provisória com "Sair". `/login` com sessão vai para `/`. `/recuperar-senha` abre com ou sem sessão. Com um código ou um desfecho pendente, qualquer dessas rotas volta à tela dona dele.
- Se a consulta de sessão não tiver `200` nem `401`, a tela diz "Não consegui verificar" e não decide.
- Se o `204` do login for seguido de `401`, a tela avisa que o navegador não guardou o acesso (cookie `Secure` sem HTTPS, ou cookies bloqueados).
- O login não valida regras: só exige os dois campos. O `401` apaga a senha e mantém o usuário.
- A recuperação não faz login. Depois de "Continuar", o login mostra "Senha redefinida", até a pessoa sair daquela tela.
- Tempos limite: 15 s no login, 30 s na recuperação, 10 s na consulta de sessão e no logout.
- A tela provisória e o botão "Sair" dela somem na Parte 26.

**Protótipo × backend.**

- O código é `XXXX-XXXX-XXXX-XXXX`, não seis palavras, e a senha mínima é 15, não 8.
- Faltava o passo do código novo.
- O login trazia valores preenchidos e "a senha do administrador"; nenhuma das telas tinha o botão de mostrar senha.
- Nenhuma desenhava erro, bloqueio ou servidor ocupado.
- A dica "com hífens, com espaços ou tudo junto, em maiúsculas ou minúsculas" é verdadeira (o servidor ainda lê O como 0, e I e L como 1).

**Testes** (30/12/2026, stack isolado, dados fictícios, Chrome sem janela).

- Tempos, pela porta do proxy: login de 0,06 a 0,28 s sozinho e até 0,15 s com 4 ao mesmo tempo; recuperação de 0,14 a 0,15 s sozinha e de 0,18 a 0,29 s com 4.
- Trava: a 5ª senha errada dá `429` de 1 minuto, e a tela destravou sozinha. Rajada: `429` do proxy, sem travar.
- `503`: não sai de um endereço só, porque o limite de tentativas já põe os pedidos dele em fila. Com 400 logins de endereços diferentes, de dentro do contêiner do proxy, 160 deram `503`. A resposta capturada está nos testes; a mensagem na tela ficou só em teste automatizado.
- Recuperação: o código mostrado funcionou pela API; o anterior passou a dar `403`, a senha antiga `401`, e uma sessão aberta antes terminou.
- **App pausado no envio:** a tela deu o resultado ambíguo aos 30 s e, ao retomar o app, **a senha tinha sido trocada** e o código digitado já não valia.
- Cookie `Secure` por `http://<IP do contêiner>`: o aviso apareceu.
- Em 320 px, nada passa da largura da tela.
- Nenhum erro de página, nenhuma violação de CSP; senhas, códigos e cookies não apareceram no armazenamento, no endereço, no console nem nos logs dos três serviços.

**Não testado:** Firefox, Safari, Windows, macOS, celular, leitor de tela, certificado real, gerenciador de senhas e impressora de verdade.

### Lista de doadores (Parte 26)

**Problema.** Depois de entrar havia só uma tela provisória. Faltava a tela 6: ver, buscar e paginar os doadores, sem escrever nada, e tratar a sessão que expira no meio do uso.

**Alternativas.**

- **Busca automática, 300 ms depois da última tecla (escolhida), ou por Enter.** Com Enter a pessoa precisaria saber que há um passo a mais, e no celular a tecla muda de lugar. O atraso evita um pedido por letra.
- **Termo em memória (escolhido) ou no endereço.** No endereço, a busca sobreviveria a um recarregamento, mas um CPF digitado iria para o histórico do navegador e para o `Referer`.
- **Janela de números com reticências (escolhida) ou só Anterior e Próxima.** Com 100 páginas, só as setas não permitem pular. Quando as reticências esconderiam uma página só, aparece o número.
- **Uma tabela reestilizada como cartões (escolhida) ou duas estruturas.** Duas exigiriam esconder uma do leitor de tela e manteriam dois desenhos em dia. O custo: os `role` têm de ser escritos à mão, porque o navegador os tira de uma tabela com `display` trocado. O CSS do cartão está todo em `frontend/src/styles/donor-cards.css`.
- **Sessão expirada no layout de quem entrou (escolhido) ou em cada tela.** A tela só avisa (`useSessionExpired`, em `components/`); quem sabe sair é o layout, e as próximas telas o herdam. Nenhuma feature importa de outra.
- **Descartar resposta velha com `AbortSignal` mais um contador (escolhido) ou só com `AbortSignal`.** O cancelamento poupa rede; o contador protege quando a resposta já estava a caminho.
- **Combinar o sinal do chamador e o tempo limite à mão (escolhido) ou com `AbortSignal.any`,** que exige navegadores mais novos.

**Como ficou.**

- `/` fica dentro de uma rota-layout (`pages/SignedInRoute` e `features/session/SignedInLayout`): barra com a marca e "Sair", e a tela da rota. A tela provisória e o `UnderConstruction` saíram.
- O front envia `GET /api/donors` com `page` e `size=10` sempre, `search` só com termo, e nunca `sort`.
- Nos cartões a paginação não tem números: "Mostrando…" e, embaixo, uma linha com "Anterior", "Página N de T" e "Próxima". Abaixo de 360 px os espaços e a fonte diminuem, para caber "Página 1.002 de 1.002".
- Um `401` da lista esvazia a tela e leva ao `/login` com "Sua sessão expirou. Entre de novo.", guardado em memória. Um `401` que chega durante o "Sair" não gera o aviso, a não ser que a saída falhe.
- Página além do fim (doadores removidos): o front pede a última, uma vez só.
- Num erro, as linhas, a contagem e a paginação saem, para nada parecer atualizado.
- Numa busca nova as linhas antigas ficam esmaecidas e a contagem vira "Buscando…"; numa troca de página a contagem fica.
- Tempo limite: 10 s (o padrão do front).

**Protótipo × backend.**

- O backend manda CPF e telefone só com dígitos; a máscara é do front, e o que não tem o tamanho esperado aparece como veio.
- A cidade vem sem o estado (o protótipo tinha "/MG", retirado).
- Além dos 8 grupos usuais há `FO-` e `SD`, mostrados como "Falso O-" e "Sangue dourado".
- "Admin" saiu: não há rota que diga quem entrou.
- A busca não olha telefone nem cidade. Não diferencia acento nem maiúscula; `%`, `_` e `\` são literais.
- O backend não limita o termo, mas com 8.000 caracteres responde `400` e com 9.000, `414`, em HTML: o campo tem `maxLength` 120.
- `size=0`, negativo ou não numérico vira 10, e `page` inválida vira 0, sem `400`.
- O nome longo quebra linha (o protótipo cortava com reticências). CPF, RG e telefone nunca quebram.

**Testes** (31/12/2026, stack isolado, dados fictícios, Chrome sem janela 159).

- Com 1.000 doadores, pela porta do proxy, 20 repetições (mediana / máximo): lista 11 / 23 ms; última página 14 / 18; busca por nome 18 / 63; por CPF parcial 13 / 20; sem resultado 12 / 17. 10 em paralelo: máximo 75 ms.
- Digitar "duarte" gerou um pedido. A resposta atrasada de propósito foi cancelada pela própria página.
- Com 120 doadores: primeira, meio e última página; 20 removidos com a tela na página 11 e pedida a 12: o front pediu a 12 e depois a 10.
- App pausado: erro aos 10 s, e "Tentar de novo" funcionou depois de retomar. `500` e corpo ilegível (simulados no navegador): mensagem de erro.
- Cookie de sessão apagado: login com o aviso; depois do "Sair" e do "voltar", nenhum nome no documento.
- O termo (um CPF fictício) e os nomes não apareceram em armazenamento, cookies visíveis, endereço, título, histórico nem console; nenhuma ocorrência dos termos procurados nos logs do proxy e do app.
- A tabela vira cartões abaixo de 860 px. A 1280, 860, 859, 727, 720, 375 e 320 px: sem rolagem horizontal; botões e campo com 44 px ou mais.
- Com 10.016 doadores, na primeira página, na 4 e na última, a 320, 359, 360 e 375 px: a paginação fica em uma linha, nada cortado.
- Nenhum erro de página nem violação de CSP (o Chrome anota os `401` e o `500` como falha de rede).

**Impressão.** Não é tratada: imprimir a lista sai como na tela, sem o botão "Sair", **com os dados dos doadores**.

**Não testado:** Firefox, Safari, celular de verdade, toque e leitor de tela (a árvore de acessibilidade foi conferida só pelo Chrome).

### Restaurar um backup (Parte 27)

**O problema.** O backend restaura um backup numa instalação nova desde a Parte 13, mas só pela API, com um corpo montado à mão. A tela 2 tinha apenas "Começar do zero".

**Decisões e alternativas comparadas:**

- **Corpo montado como `Blob` (escolhido) ou lendo o arquivo para a memória.** `new Blob([tamanho, senha, arquivo])` leva o arquivo ao pedido sem o JavaScript lê-lo: não há cópia dele na página para mostrar, registrar ou esquecer.
- **Sem filtro de extensão (escolhido) ou `accept=".drbak"`.** Quem sabe o que é um backup é o servidor; um filtro esconderia um arquivo renomeado.
- **Senha limpa só quando o backup é recusado (escolhido) ou em todo erro.** Ela é apagada no 409 e nos 422, em que repetir o envio não adianta. Fica na senha errada (dá para conferir com o olho), no "não é backup" e no 413 (o problema é o arquivo), no ocupado, sem conexão, no bloqueio e no resultado duvidoso (dá para reenviar com um clique).
- **Resultado duvidoso decidido pela consulta de `GET /setup/status` (escolhido) ou por uma nova tentativa às cegas.** Sem resposta, com 5xx ou com uma resposta estranha, a restauração pode ter acontecido. Se o servidor diz que já há usuário, a pessoa vai ao login com "Parece que a restauração terminou"; se não, a tela diz que nada foi confirmado e oferece "Tentar de novo". Um 404 nessa nova tentativa leva ao mesmo aviso.
- **Marca à esquerda por variante de `Page` (escolhido) ou por cabeçalho próprio da tela.** `Page wide` alarga a página e alinha a marca; as outras telas não passam a opção.
- **Uma vez só e um bloqueio só.** Os dois cartões dividem o "enviando" e o bloqueio (`useTurn`), porque o servidor confere os dois com o mesmo código e o mesmo contador. O aviso de bloqueio aparece uma vez, acima dos cartões, em vez de voltar à tela 1b, que perderia o arquivo escolhido.
- **O 404 no cartão B vai ao login;** o cartão A continua mostrando "O sistema já foi configurado".
- **Limite da senha.** O campo recusa o que passa de 128 caracteres em NFC, o máximo que a exportação aceita. Não usa só `maxLength` porque o navegador conta unidades UTF-16 e corta um texto colado sem avisar; o `maxLength` de 1024 fica como barreira contra um texto absurdo, e a conferência em bytes (1024) como rede de segurança.
- **Os textos do servidor de que o front depende** (`api/serverErrors.ts`, conferidos contra o Java por um teste): os três 400 só se distinguem pela `message`, e os três 422, por `error`. Um 400 desconhecido vira "senha incorreta ou arquivo alterado". Nenhum texto do servidor vai para a tela.
- **Hover só com mouse** (`@media (hover: hover)`), para o fundo não grudar no botão tocado. **Botão secundário desativado** ganhou o visual de desativado, que a regra `.button.secondary` anulava.

**Divergências entre o protótipo, o pedido e o backend:**

- Não há 503 nesta rota: "ocupado" é um **429** "Muitas requisições" com `Retry-After: 5`, quando outra derivação de chave está em andamento.
- Há um terceiro 422, "Backup grande demais" (conteúdo acima de 256 MB depois de descompactado), visto só no código.
- O proxy responde **504** depois de 60 s sem resposta do app, e 502 com o app parado, em HTML.
- O arquivo real termina em `.drbak`; o protótipo mostrava `.rdb`. O botão do protótipo levava à lista; o real leva ao login. A senha do backup ganhou o botão de mostrar. Título de 34 px na tela larga (como no protótipo); o card mantém os 36 px internos (o protótipo usa 32).
- O backup traz de volta o **hash do código de recuperação**: o código antigo vale na instalação restaurada.

**Números medidos** (stack de teste, mesma máquina):

| Medida | 120 doadores | 1.000 doadores |
|---|---|---|
| Arquivo de backup, com um logo pequeno | 3.542 bytes | não medido no navegador; 20.949 bytes pela API |
| Do clique ao login no navegador | 367 a 369 ms | 518 a 567 ms |

- Limite de arquivo no front: 16.777.216 bytes. O app aceita um corpo de até 16.779.264 bytes, e o proxy, 17.825.792.
- Tempo limite do pedido: **120 s**. O servidor leva menos de 1 s, mas o prazo inclui o envio (um arquivo de 3 MB a 50 kB/s, no navegador, respondeu em 65 s) e precisa passar dos 60 s do proxy. Numa rede ainda mais lenta o prazo estoura e vale o resultado duvidoso.

**Não testado:** leitor de tela de verdade, celular de verdade, Firefox e Safari, e o 422 "Backup grande demais" e o 413 reais pelo navegador (os dois foram resposta falsa; o 413 real foi visto pela API).


## 5. Armadilhas conhecidas e testes que as cobrem

Vieram de problemas que o projeto antigo teve. No projeto novo, cada uma vira um teste desde o início.

| # | Armadilha | Teste |
|---|-----------|-------|
| 1 | Importação sem atomicidade (transação não aplicada por chamada interna ou método privado) | Importar CSV com erro na linha 5 e conferir que nenhuma linha foi gravada |
| 2 | Excluir id inexistente cair numa exceção genérica | Excluir id inexistente deve retornar 404 |
| 3 | Estado de uma requisição guardado em atributo de serviço singleton | Duas exportações simultâneas não podem se misturar |
| 4 | CSVs com CPFs ficarem gravados em disco | Após exportar, nenhum arquivo deve sobrar em disco. Coberta: `DonorExportApiTest.leavesNoFileOnDisk` e `DonorImportServerTest.keepsTheUploadInMemoryAndCutsAboveFiveMegabytes` |
| 5 | Nome de arquivo enviado pelo usuário usado como caminho | Upload com nome `../x.csv` não pode escrever fora da pasta. Coberta: `DonorImportApiTest.logsOnlyCounts` |
| 6 | Valor vazio convertido para número na importação | Exportar com peso nulo e reimportar |
| 7 | CSV sem aspas e charset padrão | Complemento com `;` e nome com acento sobrevivem à ida e volta |
| 8 | Busca por nome normalizando só parte dos acentos | Buscar "joao" deve achar "João"; "conceicao" deve achar "Conceição" |
| 9 | Busca por CPF falhar sem a máscara | Buscar `36238916060` deve achar `362.389.160-60` |
| 10 | Consulta com `JOIN` sem `FETCH`: N+1 nas listagens e doador sem endereço sumindo da busca | Listar doadores sem consultas em excesso; doador sem endereço (o endereço é opcional) aparece na busca |
| 11 | Campos opcionais nulos causando `NullPointerException` | Cadastrar sem esses campos não pode retornar 500 |
| 12 | Valor de enum inválido virar erro 500 | Deve retornar 400 com mensagem |
| 13 | CPF validado só por tamanho | `aaaaaaaaaaaaaa` deve ser rejeitado; usar `@CPF` |
| 14 | Mensagem de validação divergir da regra | Mensagem e regra alinhadas |
| 15 | Front ler `error.response.status` sem checar se há `response` | Back fora do ar mostra erro de rede, não `TypeError` |
| 16 | Login montar o corpo por concatenação | Senha com `&`, `+` e `%` autentica |

## 6. Backup e CSV: papéis diferentes

| | CSV | Backup |
|---|-----|--------|
| Função | **Mesclar**: importa só quem ainda não existe | **Restaurar**: só numa instalação nova (sem administrador e sem doadores) |
| Conteúdo | Só doadores | Doadores, usuário, configurações, logo |
| Proteção | Nenhuma (avisar na exportação) | Criptografado com senha do usuário |
| Uso típico | Juntar cadastros de duas instalações, abrir no Excel | Cópia de segurança, reinstalar, mudar de servidor |

Pontos de atenção do backup:
- A tela de primeiro uso precisa oferecer **restaurar backup** como alternativa a criar o administrador (numa instalação nova ainda não existe login), quando `GET /setup/status` disser `canRestore: true`.
- O arquivo precisa ficar em local seguro, fora de onde o sistema está instalado, senão não vale na hora de reinstalar.
- Perder a senha do backup é perder o backup; isso deve estar escrito na tela.


## 7. Modelagem

Pacote `com.santosediego.donorregistry`, consistente com o `artifactId` `donor-registry`. Nomes de classe, tabela e coluna em inglês; tabelas com prefixo `tb_` e colunas em `snake_case`.

### Donor (`tb_donor`)
| Campo | Tipo | Observação |
|-------|------|------------|
| `id` | `Long` | gerado pelo banco (identity) |
| `name` | `String` | até 120, obrigatório |
| `cpf` | `String` | 11 dígitos, único, obrigatório; a máscara é só de exibição |
| `rg` | `String` | até 20, opcional |
| `birthDate` | `LocalDate` | obrigatório |
| `gender` | `Gender` | obrigatório |
| `bloodType` | `BloodType` | opcional |
| `weight` | `BigDecimal` | em kg, uma casa decimal, opcional |
| `maritalStatus` | `MaritalStatus` | opcional |
| `phone` | `String` | só dígitos, obrigatório |
| `address` | `Address` | opcional; lado inverso da relação (`mappedBy`) |
| `createdAt` | `Instant` | `@PrePersist`; coluna não atualizável |
| `updatedAt` | `Instant` | `@PreUpdate` |

### Address (`tb_address`)
Relação 1:1 **opcional** com `Donor`: o `Address` é o lado dono, com a chave estrangeira `donor_id` (obrigatória, única, `ON DELETE CASCADE`). **Excluir o doador exclui o endereço** (`cascade` e `orphanRemoval` no `Donor`, mais o `ON DELETE CASCADE` no banco). O lado inverso não pode ser preguiçoso. A listagem não carrega a entidade `Address`: usa `LEFT JOIN` com projeção direta no DTO (ver "Listagem e busca"); `LEFT JOIN FETCH` só serve onde a entidade inteira for necessária.

| Campo | Tipo | Coluna | Observação |
|-------|------|--------|------------|
| `id` | `Long` | `id` | gerado |
| `street` | `String` | `street` | até 150 |
| `number` | `String` | `street_number` | até 10; texto, porque existe `15B` e `S/N` |
| `complement` | `String` | `complement` | até 100, opcional |
| `neighborhood` | `String` | `neighborhood` | até 80 |
| `zipCode` | `String` | `zip_code` | 8 dígitos |
| `city` | `String` | `city` | até 100 |
| `state` | `String` | `state` | UF da lista das 27 (enum `State`) |

As colunas obrigatórias do endereço (todas menos `complement`) passam a ser `NOT NULL` também no banco (Parte 7.1). A API continua validando e devolvendo as mensagens (ver abaixo).

### Datas
`Instant` em UTC, gravado como `TIMESTAMP` sem fuso (propriedades `hibernate.type.preferred_instant_jdbc_type=TIMESTAMP` e `hibernate.jdbc.time_zone=UTC`). Sem `columnDefinition` nas entidades. As datas vêm de `@PrePersist` e `@PreUpdate`, não da auditoria do Spring Data. Nos dados de exemplo o `created_at` é informado com valor fixo, porque o Liquibase não passa pelo `@PrePersist`.

### Enums
Cada enum tem `id` (código curto) e `description` (rótulo em português), mais um `fromId` estático. Persistir **como texto com o código curto, nunca como ordinal**. Valor inválido na API retorna 400. O back expõe as opções para o front (fonte única).

- **Gender:** `MALE("M", "Masculino")`, `FEMALE("F", "Feminino")`, `OTHER("OT", "Outro")`.
- **BloodType:** `A_POSITIVE("A+")`, `B_POSITIVE("B+")`, `AB_POSITIVE("AB+")`, `O_POSITIVE("O+")`, `A_NEGATIVE("A-")`, `B_NEGATIVE("B-")`, `AB_NEGATIVE("AB-")`, `O_NEGATIVE("O-")`, `FALSE_O_NEGATIVE("FO-", "Falso O-")`, `GOLDEN_BLOOD("SD", "Sangue dourado")`. Os dois últimos são tipos raros reais (fenótipo Bombay e Rh-null).
- **MaritalStatus:** `SINGLE("SOL", "Solteiro")`, `MARRIED("CAS", "Casado")`, `SEPARATED("SEP", "Separado")`, `DIVORCED("DIV", "Divorciado")`, `WIDOWED("VIU", "Viúvo")`, `STABLE_UNION("UNI", "União estável")`.

### API de doador (decisões da Parte 4)
- **URL base `/donors`.** POST cria e devolve **201** com cabeçalho `Location`; GET `/donors/{id}` busca; id inexistente devolve **404** no formato `StandardError`.
- **JSON em inglês.** O endereço é um objeto aninhado, `"address": { ... }`, ou `null`.
- **Escrita estrita:** CPF, celular e CEP só aceitam dígitos; valor com máscara devolve **400** com mensagem clara. Quem mascara é o front, só para exibir. A **busca** (Parte 4.2) tolera máscara e tira o que não é dígito antes de consultar.
- **Enums viajam pelo código curto** (`"M"`, `"A+"`, `"SOL"`), nunca pelo nome Java. Valor inválido devolve 400 listando os valores aceitos.
- **CPF duplicado devolve 409** com a mensagem "Já existe um doador cadastrado com este CPF.", sem dados do doador existente (privacidade). A verificação acontece antes de gravar, e a restrição única do banco é a rede de segurança para requisições simultâneas, também mapeada para 409.
- **Resposta** traz `id`, `createdAt` e `updatedAt`. Erros no formato `StandardError`; erros de validação trazem a lista de campos com a mensagem de cada um.

### Listagem e busca (Parte 4.2)
- **Endpoint:** `GET /donors?search=&page=&size=&sort=`. Resposta no envelope `PagedModel` do Spring (`content` e `page` com `size`, `number`, `totalElements`, `totalPages`). Cada item é um `DonorSummaryDTO`: `id`, `name`, `phone`, `cpf`, `rg`, `bloodType` (código curto) e `city` (nulo quando não há endereço). O endereço completo fica no `GET /donors/{id}` e no futuro relatório.
- **Busca (`search`, opcional):** vazio ou ausente = sem filtro. Com valor, o doador entra se **qualquer** condição for verdadeira:
  - **Nome:** termo (com `trim`) contido no nome, ambos passando por `LOWER(TRANSLATE(x, 'áàâãä…ñÁÀÂÃÄ…Ñ', 'aaaaa…nAAAAA…N'))` (a lista completa fica numa constante só, no código). O `TRANSLATE` vem antes do `LOWER` para não depender do locale do banco. `joao` acha `João` e `Joao`; `conceicao` acha `Conceição`. Sem coluna nova.
  - **CPF:** só quando o termo, descontados `.`, `-` e espaços, tem apenas dígitos; busca esses dígitos contidos no CPF.
  - **RG:** compara sem pontuação e sem diferenciar maiúscula de minúscula: `LOWER(REPLACE(...))` na coluna (remove `.`, `-`, `/` e espaço, com `REPLACE` aninhado por ser portável entre H2 e PostgreSQL) e o mesmo tratamento do termo em Java. `00000.199`, `00.000.199` e `mg-00.000.199` acham `MG-00.000.199`. Se o termo limpo fica vazio (`.`), o padrão do RG é vazio e não casa ninguém. O RG não tem formato único (cada estado emite o seu), então só esses quatro caracteres são ignorados. Decisão revista na QA da Parte 4.2: antes a busca era literal.
- **Consulta:** `LEFT JOIN` do endereço só para obter `city`, com projeção direta no DTO (nenhuma entidade `Address` é carregada) e consulta de contagem separada. Uma página gera 2 consultas, qualquer que seja o `size`. Doador sem endereço aparece (armadilha #10).
- **Paginação:** `page` começa em 0; `size` padrão 10, máximo 100 (acima disso é reduzido a 100). Ordenação padrão por `name` crescente; `sort` só aceita `name` e `createdAt`, `asc` ou `desc`; outro campo devolve 400 listando os aceitos. Lista vazia devolve 200 com `content` vazio.

### Atualização e exclusão (Parte 4.3)
- **`PUT /donors/{id}` substitui o doador por inteiro.** Corpo igual ao do POST (sem `id`), mesmas validações e mensagens. Devolve **200** com o `DonorDTO` atualizado; id inexistente devolve **404**. Campo opcional ausente no corpo **vira nulo** (não mescla). O DTO de entrada é o mesmo do POST, por isso se chama `DonorRequestDTO` (e `AddressRequestDTO`).
- **O CPF pode ser alterado.** A verificação de duplicidade exclui o próprio doador (`existsByCpfAndIdNot`), então atualizar sem mudar o CPF não devolve 409. CPF de outro doador devolve 409 com a mesma mensagem do cadastro; a restrição única do banco continua como rede de segurança (também 409).
- **Endereço no PUT:** (1) sem endereço e corpo com `address`: cria; (2) com endereço e corpo com `address`: atualiza o registro existente **no lugar** (trocar o objeto por um novo faria o Hibernate dar `INSERT` antes do `DELETE` e violaria a unicidade de `donor_id`); (3) com endereço e corpo sem `address`: remove (`orphanRemoval`).
- **`createdAt` nunca muda.** **`updatedAt` é a "última alteração"** e muda quando qualquer dado do doador ou do endereço mudar. Como o `@PreUpdate` só dispara se a linha do doador mudar, o service compara o `DonorDTO` de antes e de depois da cópia e, se forem diferentes, atribui `updatedAt`. PUT idêntico não altera `updatedAt`. O peso é normalizado para escala 1 (como a coluna `NUMERIC(4,1)`) e `complement` vazio vira nulo, para `70` e `70.0`, `""` e `null` não contarem como mudança.
- **`DELETE /donors/{id}` devolve 204**, sem corpo; id inexistente devolve **404**. A exclusão é **definitiva** (sem exclusão lógica), pois os dados são pessoais e sensíveis. O endereço sai junto (`cascade`). O 404 vem de busca explícita antes de excluir, porque `deleteById` não lança erro para id inexistente.
- Id não numérico no caminho devolve 400.

### Validações
- `name`: obrigatório, 2 a 120 caracteres, sem espaços nas pontas. `cpf`: obrigatório, 11 dígitos, dígitos verificadores válidos (`@CPF`), único. `birthDate`: obrigatória, no passado. `gender`: obrigatório. `phone`: obrigatório, 10 ou 11 dígitos.
- Opcionais: `rg` (até 20), `maritalStatus`, `bloodType`, `weight` (maior que 0 e até 300).
- **Idade mínima e máxima para doar não é validada no cadastro:** é triagem na hora da coleta, não regra do registro.
- **Endereço:** opcional como um todo. Se for enviado, `street`, `number`, `neighborhood`, `zipCode`, `city` e `state` são obrigatórios; só `complement` é opcional. Endereço incompleto devolve 400 listando os campos. Limites: `zipCode` com 8 dígitos; `state` é uma UF da lista das 27 (ver "UF do endereço", abaixo); `street` até 150, `number` até 10, `complement` até 100, `neighborhood` até 80, `city` até 100. A ONG atende um único município, então a cidade sozinha não diferencia nada; a regra de "todos ou nenhum" existe sobretudo para praticar validação entre campos, não por necessidade da fundação.
- Mensagens de validação em português, sempre alinhadas com a regra.

### UF do endereço (Parte 9c)
- **Lista:** enum `State` (26 estados e `DF`), com a sigla (`id`) e o nome (`description`), em ordem alfabética de sigla. A ordem **não** faz parte do contrato. Será a fonte da lista de opções do front (ainda sem rota).
- **Contrato inalterado no sucesso:** o JSON continua `"state": "MG"`, `Address.state` e `AddressDTO.state` continuam `String`, a coluna continua `VARCHAR(2)`.
- **Estrito:** só a sigla exata, em maiúsculas. `mg`, ` MG` e `MG ` são recusados; sem `trim` nem `toUpperCase`.
- **Mudança de contrato (antes e depois):**

| `state` enviado | Antes | Depois |
|---|---|---|
| duas maiúsculas que não são UF (`TT`) | aceito e gravado | 400 `StandardError`, listando as siglas |
| fora do formato (`mg`, ` MG`) | 400 `ValidationError` em `address.state` | 400 `StandardError`, listando as siglas |
| vazio ou só espaços | 400 `ValidationError`, "O estado deve conter 2 letras maiúsculas." | 400 `ValidationError`, "O estado é obrigatório." |
| ausente ou nulo | 400 `ValidationError`, "O estado é obrigatório." | igual |

- **Ordem das checagens:** como no gênero, a lista só é conferida no serviço (`State.fromId`), depois da validação dos campos, do 404 (no `PUT`) e do CPF duplicado. Um pedido com CPF duplicado e UF `TT` recebe 409. Em todos os casos nada é gravado.
- **Só a escrita valida.** `GET`, listagem e exportação devolvem o que está gravado, então um doador antigo com UF inválida continua legível e exportável. Um `PUT` dele sem corrigir a UF dá 400, mesmo que a intenção seja mudar outro campo.
- **UF sem `CHECK` no banco (decidido na Parte 16c):** um doador antigo com UF inválida continua legível, e a lista de 27 siglas em SQL seria mais uma cópia. `gender`, `marital_status` e `blood_type` têm `CHECK`.
- Não há conferência da UF contra a cidade ou o CEP.

### Tipo sanguíneo (decisão)
- O `bloodType` continua **opcional na API**; `null` significa "a confirmar".
- **Quem obriga a escolha explícita é o front:** botões de A+ a O- mais "Não sei / a confirmar", nenhum marcado ao criar, e o Salvar só habilita depois de escolher.
- A lista mostra "a confirmar" quando o tipo for nulo, e o filtro ganhará a opção "sem tipo".
- Como o PUT é substituição completa, o formulário de edição precisa reenviar todos os campos que vieram do GET.

### Convenções
- **Convenção de ordem das colunas** (uma convenção, não uma regra rígida): (1) identificação (`id` e o que identifica a linha); (2) dados, dos mais "orgânicos" ou identificadores aos mais acessórios (tipo sanguíneo e peso antes de estado civil e telefone); (3) chaves estrangeiras; (4) colunas técnicas (como `singleton`); (5) `created_at` e `updated_at`. Sem datas, a tabela termina no último grupo que tiver. Desde a primeira versão, a ordem das colunas existentes não se mexe, e coluna nova entra por um changeSet novo, no fim da tabela (o `ADD COLUMN` do PostgreSQL não insere no meio, nem antes das datas).
- Sem `columnDefinition` específico de banco nas entidades. Enums sem setters. Sem anotações de Jackson nas entidades: o JSON é assunto dos DTOs.
- Injeção por construtor, sem `@Autowired` em atributo. Sem Lombok e sem MapStruct: construtores, getters e setters escritos à mão, e mapeamento DTO ↔ entidade manual.
- Pacotes por funcionalidade, com subpacotes por camada (ver "Pacote `donor`"); controllers se chamam `Resource`.
- Busca sem acento com `TRANSLATE` completo (letras acentuadas em minúsculas e maiúsculas), aplicado **antes** do `LOWER` e nos dois lados (coluna e termo), com a lista de caracteres definida uma única vez. Assim o resultado não depende do locale do banco.

## 8. Segurança e privacidade: checklist

- [ ] Nenhum segredo, senha ou telefone real no repositório (incluindo o histórico).
- [ ] ~~Segredo do JWT e senha do banco aleatórios por instalação.~~ Substituído pela decisão de sessão (não há segredo de JWT).
- [ ] Senha do banco aleatória por instalação.
- [ ] Sem senha padrão do administrador.
- [ ] ~~CORS restrito à origem do front.~~ Substituído: front e API na mesma origem, sem CORS (ver seção 4, Autenticação).
- [ ] Backup criptografado; CSV com aviso de dados pessoais.
- [ ] Código de configuração no primeiro uso (exigido na API, contador único de tentativas) e HTTPS quando hospedado.
- [ ] Logo e contato fora do código; dados de exemplo todos fictícios.
- [ ] Nada com dados pessoais gravado em disco sem necessidade (sem `export/` e `import/`).
- [ ] Dados pessoais e de saúde (tipo sanguíneo): tratar como sensíveis também na documentação.
- [ ] Nenhum dado pessoal nos logs do nginx, do PostgreSQL e do app (Parte 15, com os limites ditos na seção "Logs sem dados pessoais").

## 9. Telas (protótipos)

Canvas "Registro de Doadores":
1. Primeiro acesso (código de configuração)
   - 1a. Código incorreto
   - 1b. Bloqueio por tentativas
2. Primeiro uso (começar do zero ou restaurar backup)
3. Código de recuperação
4. Login
5. Recuperar senha
6. Lista de doadores (busca, paginação, menu Arquivos)
7. Cadastro, visualização e edição (um único componente)
8. Escolher doadores para o relatório ("Selecionar todos" = todos os resultados da busca)
9. Relatório A4 em HTML
10. Configurações e backup

### Decisões de texto e interface

- **Nada preso a um computador.** O sistema roda local ou hospedado, então nenhum texto diz "este computador" ou "esta máquina". Usar "sistema" e "instalação".
- **Dois códigos com nomes distintos:** "código de configuração" (do servidor, uso único na instalação) e "código de recuperação" (do usuário). Nunca usar um nome pelo outro.
- **Backup:** a orientação é só "Guarde em local seguro". Sem sugerir pendrive (corrompe com o tempo) e sem explicar demais. O aviso de que **a senha do backup não é recuperável** fica nas Configurações, antes de criar o backup, que é quando serve.
- **Sem mensagens que soem como bronca.** Na restauração, senha vazia ou errada é tratada pela validação do próprio sistema, sem texto do tipo "se perdeu, comece do zero".
- **Restaurar backup não troca a senha.** O checkbox "definir nova senha ao restaurar" foi descartado: duplicava o que o código de recuperação e o comando de redefinição do administrador já resolvem.
- **Código de recuperação:** mostrado em uma linha só, no mesmo formato que se digita (`grupo-grupo-...` ou `palavra-palavra-...`), sem balões nem numeração, para ninguém anotar errado.
  - Os hífens não fazem parte do segredo: a segurança está nas 6 palavras. Em uma senha comum (como a do VeraCrypt) o programa compara a string exata, então o hífen conta; aqui o servidor normaliza antes do hash (remove acento, minúsculas, descarta o que não é letra), igual às frases de recuperação de carteiras de criptomoeda.
  - Por isso aceita hífen, espaço ou tudo junto. A tela de recuperar senha avisa isso em uma linha.
  - Ao exibir o código, pode ser oferecido copiar, imprimir e a confirmação "Anotei o código" antes de continuar.

### Decisão adiada: formato do código de recuperação

**Resolvida na Parte 7.5b:** caracteres aleatórios (Base32 Crockford, 16 caracteres em 4 grupos de 4, **sem** dígito verificador). Detalhes na seção 4, Autenticação, "Código de recuperação (Parte 7.5b)".

~~Será decidida lá na frente, na etapa de autenticação.~~ Critérios combinados: **fácil para o usuário** e **sem dependência nem influência externa** no repositório (nenhuma lista ou licença de terceiros).

| Opção | Segurança | Licença | Anotar à mão | Observação |
|-------|-----------|---------|--------------|------------|
| Caracteres aleatórios (Base32 Crockford, 16 caracteres em 4 grupos de 4, com dígito verificador) | 80 bits | nenhuma | médio | Mais simples de implementar. Alfabeto sem I, L, O e U; na entrada, O vira 0 e I/L viram 1. Era o formato do primeiro mock (`K7QM-4XD2-9TWP-HN6R`). |
| Palavras em português (Diceware, 6 palavras) | ~77 bits | **precisa de lista livre**: a Dadoware (Thoughtworks) é CC BY-NC e não serve; teria que ser lista própria, feita de fonte livre | fácil | Trabalho extra: montar e testar a lista (sem acento, 4 a 7 letras, sem nomes próprios nem ambiguidade). |
| Palavras em inglês (lista da EFF, a mesma lógica do Bitwarden) | ~77 bits | permissiva (conferir) | ruim para quem não lê inglês | Descartada pelo público brasileiro. |

Notas:
- A segurança é parecida nas duas primeiras (7 palavras ou 20 caracteres sobem para 90 a 100 bits). A escolha é de usabilidade e de dependências, não de segurança.
- As telas 3 e 5 do protótipo mostram o formato de 6 palavras **só como exemplo**; o formato final vem desta decisão.
- As telas 3 e 5 de `docs/design` mostram o código em **palavras** e serão ajustadas para o formato decidido (`XXXX-XXXX-XXXX-XXXX`) na parte do front, como o "Admin".
- Princípio para o repositório: não embutir lista, dicionário ou arquivo de terceiros cuja licença restrinja uso comercial ou redistribuição.


### Versionamento (Parte 8)
- **Onde roda:** o workflow `release-please.yml` roda só na `main`, com a branch-alvo explícita (`target-branch: main`), porque o padrão da action é a branch padrão do repositório, que pode não ser a `main`. O release nasce do que foi validado. O commit da versão só existe na `main`, então depois de cada release há um PR `main` → `dev` (`chore: sync main into dev`). Descartado: rodar na `dev`, que marcaria com tag código ainda não validado.
- **Exceção de branch:** o PR de release vem da branch do robô direto para a `main`.
- **Tipo de merge:** só merge commit. O release-please lê os commits um a um, então **todo** commit segue Conventional Commits. Ele também lê a descrição do merge commit, que o GitHub preenche com o título do PR: ela é apagada no merge, para a mudança não sair duplicada. `BEGIN_COMMIT_OVERRIDE` não funciona com merge commit.
- **`0.x`:** `bump-minor-pre-major` ligado (`feat!` vai para `0.(x+1).0`) e `bump-patch-for-minor-pre-major` desligado (`feat` continua sendo minor). A `1.0.0` só a pedido, com o rodapé `Release-As: 1.0.0`.
- **Primeira versão:** manifesto em `0.0.0` e `initial-version` `0.1.0`, sem nada para limpar depois. `release-type` `maven` com `skip-snapshot`: o `pom.xml` fica com a versão publicada até o release seguinte.
- **CHANGELOG:** na raiz, com o histórico completo e só Features, Bug Fixes e mudanças incompatíveis. A `0.1.0` sai com linhas duplicadas, vindas dos merges antigos; descartado editar à mão ou cortar o histórico. Tag `vX.Y.Z`, sem nome de componente.
- **CI do PR de release:** com o `GITHUB_TOKEN`, a execução espera a liberação manual (**Approve workflows to run**). Descartados: token pessoal ou GitHub App (credencial de escrita para guardar e renovar) e afrouxar o ruleset.
- **Permissões:** nenhuma no topo do workflow; no job, `contents`, `pull-requests` e `issues` com escrita. A action é fixada por hash.
- **Limite conhecido:** `build(deps)` e `ci(deps)` não geram versão; uma correção de segurança vinda do Dependabot sai junto do próximo `fix` ou `feat`.

### Quando a `main` virar a branch padrão

Hoje a padrão é a `dev`. Na troca:

- (a) Trocar a branch padrão em **Settings** → **General**.
- (b) `README.md`: o badge do CI passa de `branch=dev` para `branch=main`; a frase "acompanhe a branch `dev`" continua valendo.
- (c) `.github/dependabot.yml`: acrescentar `target-branch: dev` em cada ecossistema (hoje nenhum tem), senão o Dependabot passa a abrir PR direto na `main`.
- (d) Atualizar os textos que dizem que a `dev` é a padrão: `README.md`, este arquivo, `CLAUDE.md` e os comentários do `release-please.yml`.
- (e) O `target-branch: main` do release-please não muda.

## 10. Perguntas em aberto

- **Licença:** MIT, já no `LICENSE`. Falta preencher `<licenses>` no `pom.xml` e decidir o que entra no README sobre dados pessoais: o projeto trata CPF e tipo sanguíneo.
- ~~**Autenticação:** JWT ou sessão (decidir ao chegar na etapa).~~ Substituído: decidido por sessão com cookie.
- ~~**Topologia front/API** (mesmo site ou domínios diferentes): decidir antes da Parte 7.3.~~ Substituído: mesma origem, ver seção 4, Autenticação.
- ~~**Formato do código de recuperação** (caracteres ou palavras em português): decidir na etapa de autenticação; ver "Decisão adiada" na seção 9. Qualquer lista de palavras precisa ser livre.~~ Resolvida na Parte 7.5b: caracteres (Base32 Crockford, 16 caracteres, sem dígito verificador).
- ~~**Tipo de merge** (squash ou merge commit) e comportamento do release-please nas versões `0.x`: decidir na Parte 8.~~ Resolvida: ver "Versionamento (Parte 8)".
- **Testcontainers** (testar contra PostgreSQL real em vez de só H2): decidir depois da Parte 5.
- **Repositório template** extraído deste projeto, depois da Parte 8.
