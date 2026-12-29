# Coleção do Postman

[`donor-registry.postman_collection.json`](donor-registry.postman_collection.json) tem uma requisição para cada rota da API, mais a pasta "Validation cases". Todos os dados são fictícios.

## Importar e configurar

1. No Postman: **Import** e escolha o arquivo.
2. Suba a API (ver [`docs/DOCKER.md`](../DOCKER.md)).
3. Ajuste a variável de coleção **`host`** se a API não estiver em `http://localhost:8080` (no Docker, é a porta `PROXY_PORT` do `.env`). Não ponha `/api` no `host`: as requisições já o levam. Por isso a coleção **só funciona pelo proxy (Docker)**; o app rodado direto com `./mvnw` não atende `/api`.
4. Em **Cookies → Domains Allowlist** (ou "Manage cookies"), libere o domínio do `host` (`localhost`). Sem isso o app do Postman não deixa o script ler o cookie, e toda escrita logada dá 403.

A variável **`donorId`** começa vazia e é preenchida pelo **Create donor** quando a resposta é 201; em qualquer outra resposta, o script a esvazia. A **`validationDonorId`** é a da pasta "Validation cases", preenchida pelo **Create donor with symbols in name**.

Não crie arquivo de *environment* no repositório e **nunca faça commit de um**: ele costuma guardar endereços e segredos. O `.gitignore` bloqueia `*.postman_environment.json`.

## Primeiro uso

Numa instalação nova, nesta ordem:

1. **Get setup status**: `setupRequired` deve ser `true`.
2. **Verify setup code**: troque `XXXX-XXXX` pelo código que aparece no log da API (ou no `setup-code.txt`). Responde 204.
3. **Create administrator**: o mesmo código. Guarde o `recoveryCode` da resposta, que aparece só uma vez.
4. **Login**: responde 204.

Os usuários e senhas dos corpos são exemplos. **Change password** troca a senha de exemplo do **Login** por outra; **Reset password** (com o seu código de recuperação no lugar do `XXXX-...`) volta à senha de exemplo.

## O script do CSRF

Antes de cada requisição, um script da coleção lê o cookie `XSRF-TOKEN` e o copia para o cabeçalho `X-XSRF-TOKEN`. A API exige esse cabeçalho nas escritas logadas (`POST`, `PUT`, `DELETE`), porque só quem lê o cookie da própria origem consegue enviá-lo.

A API só entrega o cookie numa resposta a um `GET`. Se uma escrita der 403, rode um `GET` qualquer (por exemplo **Get setup status**) e tente de novo.

## Repetir os testes

Os CPFs dos corpos são fixos, então criar de novo sem apagar dá **409**:

- Antes de repetir o **Create donor**, rode o **Delete donor**.

Se o **Create donor** já respondeu **409**, a `donorId` ficou vazia e o **Delete donor** não apaga o doador. Para limpar:

1. Em **List donors**, acrescente o parâmetro `search` = `51724153005` e envie. Copie o `id` da resposta. Depois, tire o parâmetro.
2. Na coleção, em **Variables**, coloque o `id` na `donorId`.
3. Envie o **Delete donor** (204).

### Pasta "Validation cases"

A pasta cria o próprio doador (CPF `11840824050`), altera e apaga no fim: não depende das outras pastas e pode ser repetida. Só precisa de login; se ainda não há cookie, rode antes um `GET` (por exemplo **Get setup status**) e o **Login**.

Se uma rodada for interrompida antes do **Delete validation donor**, o doador fica no banco. Na rodada seguinte, o **Create donor with symbols in name** responde **409** e esvazia a `validationDonorId`, e as duas requisições seguintes falham (**404**). Para limpar:

1. Em **List donors**, acrescente o parâmetro `search` = `11840824050` e envie. Copie o `id` da resposta. Depois, tire o parâmetro.
2. Na coleção, em **Variables**, coloque o `id` na `validationDonorId`.
3. Envie o **Delete validation donor** (204) e rode a pasta de novo.

## Restaurar um backup

**Export backup** devolve um arquivo binário: salve a resposta (**Save response to a file**) com o nome `backup.drbak`. A senha do backup é a enviada no corpo da requisição.

A restauração só funciona numa instalação **sem administrador e sem doadores**. O corpo não é o arquivo puro: são 2 bytes com o tamanho da senha, a senha e o arquivo. O script [`build-restore-body.py`](build-restore-body.py) monta isso (só precisa do Python 3):

```bash
python3 docs/postman/build-restore-body.py backup.drbak /tmp/corpo.bin
```

Ele pede a senha sem mostrá-la. Depois, em **Restore backup (first use)**:

1. Troque o `XXXX-XXXX` do cabeçalho `X-Setup-Code` pelo código de primeiro uso.
2. Em **Body → binary**, escolha o `corpo.bin`.
3. Envie. A resposta 200 traz a contagem de doadores; depois faça o **Login** com o usuário do backup.

O `corpo.bin` contém a senha em texto legível: **apague-o depois**, e não o grave dentro do repositório. Grave também o `backup.drbak` fora do repositório.
