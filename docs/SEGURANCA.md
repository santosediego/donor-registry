# Segurança e limites

O sistema protege o acesso pela aplicação (login, sessão, CSRF). Ele **não cifra os dados no banco**: quem tiver acesso ao servidor ou ao banco tem acesso a tudo, inclusive ao comando de redefinição do administrador. Por isso: não exponha o PostgreSQL na rede (deixe-o acessível só ao sistema; o `compose.yaml` já não o publica); proteja o `.env` (permissão restrita, por exemplo `chmod 600 .env`) e use disco cifrado no servidor; guarde os backups em local seguro (o arquivo é cifrado, mas a senha dele não é recuperável); use HTTPS na frente do sistema. Os dados dos doadores são pessoais: quem instala e opera o sistema é responsável por protegê-los. O projeto é distribuído sob a licença MIT, sem garantias.

**O que os logs registram.** Os três logs que o `docker compose logs` mostra (`proxy`, `db` e `app`) **não** registram CPF, RG, nome, telefone, senha, código de recuperação, texto digitado numa busca nem nome de arquivo enviado: só método, caminho (sem a parte depois do `?`), status, tamanho, tempo, contagens e ids. Registram o **endereço IP** de quem acessa e, na primeira subida, o **código de primeiro uso** (uso único; o log fica no disco do Docker até a rotação). Ficam três limites: o `error_log` do nginx cita a requisição inteira, com a query, quando o próprio proxy erra (app fora do ar, corpo grande demais); algumas mensagens de erro do PostgreSQL citam um valor; e o endereço da busca (`?search=`) **é dado pessoal fora do log**, por exemplo no histórico do navegador do administrador. Detalhes em `docs/PLANO.md`, seção "Logs sem dados pessoais (Parte 15)".

**O código de configuração no navegador** é mantido só em memória: não vai para `localStorage`, `sessionStorage`, cookie, endereço nem console, e recarregar a página o apaga.

**A senha e o código de recuperação no navegador** também ficam só em memória, e não vão para armazenamento, cookie, endereço, título da página nem console. A senha é descartada quando a conta é criada. O código de recuperação aparece uma única vez: o servidor guarda só o hash, e recarregar a página o perde. Copiar o código o deixa na área de transferência, e imprimir o põe no papel, com o endereço da página no cabeçalho ou no rodapé que o navegador acrescenta.

**No login e na recuperação**, a senha, o código digitado e o código novo também ficam só em memória. A senha e o código digitado são descartados quando o servidor aceita o pedido (ou quando não há como saber se aceitou). O cookie de sessão é `HttpOnly`: o front nunca o lê, e para saber se há sessão consulta uma rota protegida.

**Os dados dos doadores no navegador** existem só na memória, enquanto a lista está na tela: não vão para `localStorage`, `sessionStorage`, cookie, endereço, histórico, título nem console, e o texto da busca (que pode ser um CPF) também não. A lista some ao sair e quando o sistema percebe que a sessão expirou. Ficam três limites:

- O front só percebe que a sessão expirou ao fazer um pedido: **uma lista parada continua visível** depois de a sessão expirar, até a próxima busca ou troca de página. Bloqueie a tela do computador ao se afastar.
- Imprimir a lista põe os dados no papel.
- A busca vai na URL do pedido (`?search=`). O log de acesso do proxy não a grava, mas, **com o app fora do ar, o `error_log` do nginx grava a linha do pedido com o termo**. Trate os logs como dado pessoal.

## Restaurar um backup pela tela

- O arquivo de backup é **sensível**: guarda todos os dados dos doadores. Cifrado, mas quem tem o arquivo pode tentar adivinhar a senha fora do sistema, sem limite de tentativas. Guarde-o como guardaria o banco.
- A página não lê o arquivo: ele vai direto no pedido. A senha do backup e o arquivo ficam só em memória, e o nome do arquivo não é enviado ao servidor.
- Nem a senha, nem o nome, nem o código de configuração vão para `localStorage`, `sessionStorage`, endereço, título, console ou log. O código vai só no cabeçalho `X-Setup-Code`.
- O backup traz o usuário, a senha e o código de recuperação da instalação anterior (como hashes): quem conhece os antigos entra na nova.
- Sem HTTPS, a senha e os dados viajam sem proteção na rede.

## Dependências do front-end

O ataque mais comum a um projeto JavaScript é um pacote publicado com código malicioso, que roda sozinho na instalação. O `frontend/.npmrc` liga:

- `ignore-scripts=true`: nenhum script de instalação de dependência roda, nem na sua máquina, nem no CI, nem na imagem. Hoje só o `fsevents` (opcional, só no macOS) tem um; no Linux, a instalação, o lint, os testes e o build passam sem ele. Não testado no macOS.
- `min-release-age=3`: só entram versões publicadas há pelo menos 3 dias, tempo para um pacote malicioso ser descoberto e retirado. Precisa do npm 11.10 ou mais novo (um npm antigo ignora a opção).
- `save-exact=true`: versões exatas no `package.json`, e o `package-lock.json` é versionado.

O Dependabot espera os mesmos 3 dias (`cooldown`). Atualizações de segurança não esperam no Dependabot; no npm, uma correção recente demais é recusada até completar o prazo.

**Liberar o script de um pacote.** Leia o script antes. Depois do `npm ci`, rode só o dele:

```bash
npm rebuild <pacote> --ignore-scripts=false
```

Se ele for preciso também na imagem e no CI, acrescente esse comando depois do `npm ci` no `frontend/Dockerfile` e no `ci.yml`, num PR que diga por quê. Não desligue o `ignore-scripts`. A partir do npm 12 existe também o campo `allowScripts` no `package.json`, mas o `ignore-scripts` vale acima dele.
