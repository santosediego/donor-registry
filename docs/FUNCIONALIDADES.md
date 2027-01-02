# Funcionalidades

A lista detalhada do que a API faz, com rotas e limites.

**Já existe** (`backend/`, uma API REST em Spring Boot):

As rotas abaixo são as do sistema no Docker, atrás do proxy, que só atende a API sob `/api`. O app rodado direto, sem o proxy, atende as mesmas rotas **sem** o prefixo.

- Cadastro de doador, com endereço opcional (`POST /api/donors`), consulta por id (`GET /api/donors/{id}`), listagem paginada com busca por nome, CPF e RG (`GET /api/donors`), atualização completa (`PUT /api/donors/{id}`) e exclusão definitiva (`DELETE /api/donors/{id}`).
- **Exportação em CSV** de todos os doadores (`GET /api/donors/export`), pronta para o Excel brasileiro (`;`, acentos, CPF, telefone e CEP com máscara) e com proteção contra fórmulas. O arquivo tem dados pessoais e não é cifrado.
- **Importação de CSV** (`POST /api/donors/import`, parte `file`): lê o arquivo exportado, ou uma planilha equivalente em UTF-8 e separado por `;`, e cria só os doadores cujo CPF ainda não existe. É tudo ou nada, com os erros por linha; até 5 MB e 20 000 linhas.
- **Primeiro uso protegido:** o administrador é criado com um código de configuração (`/api/setup/...`), e o sistema devolve um código de recuperação, mostrado uma vez.
- **Login e logout** com sessão no servidor (em memória) e cookie, com limite de tentativas de login.
- **Rotas protegidas:** sem login, a API devolve 401; escritas (`POST`, `PUT`, `DELETE`) exigem o token CSRF.
- **Cabeçalhos de segurança** em toda resposta.
- **Limites da API:** corpo de até 64 KiB nas rotas que não são de envio de arquivo (acima, 413); texto com o caractere nulo é recusado (400); o token CSRF vai só no cabeçalho `X-XSRF-TOKEN`.
- **Dados da entidade:** nome, telefone e e-mail, lidos e gravados pelo administrador logado (`GET` e `PUT /api/settings`), e o **logo**, em PNG ou JPEG de até 1 MB (`PUT`, `GET` e `DELETE /api/settings/logo`).
- **Dados do relatório de doadores:** `GET /api/donors/ids?search=` devolve os ids de todos os resultados de uma busca (até 500, com a mesma regra de busca da listagem), e `POST /api/reports/donors` recebe uma lista de até 500 ids e devolve a entidade (nome, telefone, e-mail, se tem logo), a data de emissão e os doadores com todos os campos e o endereço, por nome, numa única consulta. Id repetido é unido e id que não existe mais vai em `notFound`. Quem vai montar e imprimir a página é o front, que ainda não existe; nada é gravado.
- **Alterar a senha** logado (`POST /api/auth/password`), **redefinir a senha pelo código de recuperação** (`POST /api/auth/recovery`) e o **comando de redefinição do administrador** no terminal do servidor (ver ["Perdi a senha"](EXECUTAR-LOCAL.md#perdi-a-senha)).
- **Backup criptografado:** o administrador logado gera um arquivo cifrado com uma senha própria do backup (`POST /api/backup/export`; AES-256-GCM, chave derivada por Argon2id) e uma instalação nova o restaura no primeiro uso (`POST /api/setup/restore`, só sem administrador e sem doadores, com o código de primeiro uso). Tudo ou nada; sem a senha o arquivo não se recupera. `GET /api/setup/status` informa `canRestore`.
- **UF do endereço** restrita às 27 siglas.
- **Docker:** um `docker compose` sobe banco, API e proxy (nginx). Ver ["Como rodar com Docker"](DOCKER.md).
- **Logs sem dados pessoais** nos três serviços, com os limites descritos em ["Segurança e limites"](SEGURANCA.md).
- **Coleção do Postman** com todas as rotas, em [`docs/postman/`](postman/README.md).
- Integração contínua (CI) no GitHub Actions e suíte de testes automatizados.

**Telas** (`frontend/`):

- **Primeiro acesso** (`/setup`): pede o código de configuração, confere o formato antes de enviar, mostra quantas tentativas restam e o tempo do bloqueio, e explica onde encontrar o código. Com o código aceito, passa à criação do usuário.
- **Criar o usuário** (a conta do administrador): usuário, senha e repetição, com um botão para mostrar a senha. Senhas diferentes não são enviadas; as regras são as do servidor, e a mensagem dele aparece sob o campo. Se não der para saber se a conta foi criada, a tela diz isso, em vez de dizer que falhou.
- **Restaurar um backup** (ao lado de "Começar do zero", só numa instalação sem usuário e sem doadores): escolher o arquivo, digitar a senha do backup e enviar. Volta tudo o que o backup guarda, e a pessoa entra com o usuário e a senha da instalação anterior. Cada recusa tem a sua mensagem; se a resposta se perder, a tela consulta o servidor antes de dizer qualquer coisa.
- **Código de recuperação:** mostrado uma única vez, para copiar ou imprimir. "Continuar" só libera depois de marcar que o código foi guardado, e o navegador avisa antes de fechar a aba sem isso.

- **Entrar** (`/login`): usuário e senha, com o botão de mostrar senha. Erro de usuário e de senha têm a mesma mensagem; bloqueio, limite do proxy e servidor ocupado têm texto próprio. Depois de entrar, a pessoa vê a lista de doadores.
- **Recuperar a senha** (`/recuperar-senha`): código de recuperação e senha nova. O código novo aparece uma única vez, como no primeiro acesso, e depois a pessoa entra com a senha nova. Se não der para saber se a senha foi trocada, a tela diz isso.

- **Lista de doadores** (`/`): só leitura. Contagem, busca por nome, CPF ou RG enquanto se digita, tabela (um cartão por doador no celular), páginas de 10, e o botão "Sair" na barra. Se a sessão expirar, a próxima busca ou troca de página leva ao login, com um aviso.

**Ainda não existe** (ver o ROADMAP): na lista, cadastrar, ver, editar, excluir, CSV e "Gerar lista"; as telas de relatório e de configurações; exportar o backup pela tela (Parte 10; hoje só pela API); e 2FA.
