# Como lançar uma versão

O [release-please](https://github.com/googleapis/release-please) lê os commits que chegam à `main` e abre um **PR de release**, com a versão nova no `backend/pom.xml` e o `CHANGELOG.md`. Quando você faz o merge desse PR, ele cria a tag `vX.Y.Z` e o GitHub Release. Ninguém muda a versão, cria tag nem edita o `CHANGELOG.md` à mão. A branch-alvo (`main`) é explícita no workflow (`target-branch`), porque o padrão da action é a branch padrão do repositório, que pode não ser a `main`.

O tipo do commit decide a versão: `fix:` sobe o último número (`0.1.0` → `0.1.1`); `feat:` sobe o do meio (`0.1.0` → `0.2.0`); enquanto for `0.x`, uma mudança incompatível (`feat!:`) também sobe o do meio; `docs`, `test`, `refactor`, `chore`, `build` e `ci` não geram versão. A `1.0.0` só sai a pedido: um commit com o rodapé `Release-As: 1.0.0`.

## Papel de cada branch

- `dev`: integração. Tudo chega nela primeiro, com CI verde, antes de seguir para a `main`.
- `main`: versões publicadas. Só recebe PR vindo da `dev` (exceto o PR de release do robô), e é nela que nascem as tags.

## Uma vez só: ajustar o repositório

Já foi feito neste repositório (2026-12-23).

1. No repositório, abra **Settings** → **Actions** → **General**. No fim da página, em **Workflow permissions**, marque **Allow GitHub Actions to create and approve pull requests** e clique em **Save**.
2. Abra **Settings** → **General** e desça até **Pull Requests**. Deixe marcado **Allow merge commits** e desmarque **Allow squash merging** e **Allow rebase merging**.

Não há segredo (*secret*) nem token para criar.

## O hábito em todo merge

Ao clicar em **Merge pull request**, o GitHub mostra duas caixas. **Apague o texto da caixa de baixo** (a descrição do merge commit) e só então clique em **Confirm merge**. O GitHub preenche essa caixa com o título do PR, e o release-please leria esse título como mais um commit: a mudança apareceria duas vezes no changelog. Na primeira versão publicada essas duplicatas apareceram, porque os merges antigos já tinham o texto.

## A cada versão

1. **Leve a `dev` para a `main`.** Em **Pull requests** → **New pull request**, escolha **base: `main`** e **compare: `dev`**. Use um título com `chore:` (por exemplo `chore: release dev to main`). Espere o CI ficar verde e faça o merge (apagando a descrição).
2. **Ache o PR de release.** Em um ou dois minutos aparece em **Pull requests** um PR chamado `chore(main): release X.Y.Z`. Se não aparecer, abra **Actions** → **Release Please** e veja o erro; depois de corrigir, use **Re-run all jobs**. Sem nenhum commit `feat` ou `fix` novo, ele não é aberto.
3. **Libere o CI.** No PR de release, perto do botão de merge, clique em **Approve workflows to run**. O GitHub pede isso porque o PR foi aberto por um robô. Se o botão não aparecer e o `build-and-test` ficar esperando, feche o PR e reabra (**Close pull request** → **Reopen pull request**).
4. **Confira antes do merge**, na aba **Files changed**: a versão em `backend/pom.xml` e em `.release-please-manifest.json` é a esperada (no primeiro, o GitHub também mostrou as duas primeiras linhas do `<project>` juntadas numa só, e isso era só formatação); o `CHANGELOG.md` lista o que você espera e não tem dado pessoal; nenhum outro arquivo mudou; `build-and-test` e `docker-image` estão verdes. Não faça commits nesse PR nem mexa nas etiquetas dele. Se entrar coisa nova na `main`, ele se atualiza sozinho e pede a liberação do CI de novo.
5. **Faça o merge do PR de release** (apagando a descrição).
6. **Confira o resultado.** Em **Actions**, a execução **Release Please** ficou verde; na página inicial, **Releases** mostra `vX.Y.Z` com a tag; no seu computador, `git switch main && git pull && docker compose up -d --build` sobe os três serviços (`docker compose ps` mostra `healthy` no app). Se o banco foi criado antes da `v0.1.0`, veja o aviso sobre changeSets em ["Recuperação e manutenção"](DOCKER.md#recuperação-e-manutenção).
7. **Traga a release de volta para a `dev`** (o commit da versão só existe na `main`). Em **Pull requests** → **New pull request**, escolha **base: `dev`** e **compare: `main`**, título `chore: sync main into dev`, espere o CI e faça o merge (apagando a descrição). Não apague a branch `main`. Depois, `git switch dev && git pull`.

**A exceção ao fluxo de branches:** a `main` só recebe PR vindo da `dev`, menos o PR de release, que vem da branch do robô (`release-please--branches--main...`) direto para a `main`.
