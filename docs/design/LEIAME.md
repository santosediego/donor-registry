# Protótipos de tela

Cada `*.dc.html` é uma tela do protótipo (HTML + CSS prontos, com dados fictícios). Servem de **referência visual e de estrutura** para o front-end real: cores, fontes, espaçamentos, textos e comportamento. Não são código de produção.

- `canvas.json`: posição e título de cada tela no canvas original.
- Numeração das telas, na ordem de uso: 1 Primeiro acesso (código de configuração), 1a Código incorreto, 1b Bloqueio por tentativas, 2 Primeiro uso (começar do zero ou restaurar backup), 3 Código de recuperação, 4 Login, 5 Recuperar senha, 6 Lista de doadores, 7 Cadastro, 8 Seleção para relatório, 9 Relatório (A4), 10 Configurações e backup.
- A tela 1 pede o código de configuração gerado pelo back na primeira inicialização. Só depois dela aparece a tela 2. As telas 1a e 1b são os estados de erro da tela 1.
- Nome do termo: "código de configuração" (do servidor, uso único na instalação). Não confundir com "código de recuperação" (do usuário, telas 3 e 5).
- O código de recuperação tem o formato `XXXX-XXXX-XXXX-XXXX` (telas 3 e 5).
- A tela 5 tem dois passos na mesma rota, desenhados no mesmo arquivo, um abaixo do outro: o formulário e o código novo, mostrado uma vez.
- **A tela 2 está completa desde a Parte 27:** os dois cartões (A e B), em duas colunas, com a marca à esquerda; empilhados abaixo de 820 px. O cartão B só aparece quando o servidor diz que dá para restaurar; sem ele, a tela tem um cartão só, sem letras, com a marca centralizada. Os estados do cartão B e o desenho do celular estão abaixo da tela, no mesmo arquivo.
- A tela 6 é o alvo completo. **A Parte 26 entrega:** a barra com a marca e o "Sair", o título com a contagem, a busca, a tabela (cartões no celular), a paginação e os estados desenhados abaixo da tela (carregando, sem doadores, sem resultado, erro e sessão expirada). **Ficam para a parte da tela de cada um:** o link "Configurações", o menu "Arquivos" ("Exportar CSV" e "Importar CSV"), "Gerar lista", "Cadastrar" e a coluna de ações (visualizar, editar, excluir).
