# Avisos de terceiros

## Distribuído com o front (vai na imagem do proxy)

| Componente | Licença | Texto |
|---|---|---|
| React, React DOM e Scheduler | MIT | [`MIT-react.txt`](frontend/public/licenses/MIT-react.txt) |
| React Router | MIT | [`MIT-react-router.txt`](frontend/public/licenses/MIT-react-router.txt) |
| `cookie-es` (vem com o React Router) | MIT | [`MIT-cookie-es.txt`](frontend/public/licenses/MIT-cookie-es.txt) |
| `@remix-run/route-pattern` (vem com o React Router) | MIT | [`MIT-route-pattern.txt`](frontend/public/licenses/MIT-route-pattern.txt) |
| Fonte Bricolage Grotesque | SIL OFL 1.1 | [`OFL-bricolage-grotesque.txt`](frontend/public/licenses/OFL-bricolage-grotesque.txt) |
| Fonte Instrument Sans | SIL OFL 1.1 | [`OFL-instrument-sans.txt`](frontend/public/licenses/OFL-instrument-sans.txt) |
| Fonte IBM Plex Mono | SIL OFL 1.1 | [`OFL-ibm-plex-mono.txt`](frontend/public/licenses/OFL-ibm-plex-mono.txt) |

Na imagem, os textos e o aviso ficam em `/licenses/` (por exemplo `/licenses/NOTICE.txt`).

## Ferramentas de construção, não distribuídas

Usadas para construir, verificar e testar o front. Não vão para a imagem final. Têm licença fora da lista do projeto (MIT, Apache 2.0, BSD, ISC) e foram aceitas por isso:

| Ferramenta | Licença | Vem com |
|---|---|---|
| `lightningcss` (e os binários por plataforma) | MPL-2.0 | Vite |
| `minimatch` e `@isaacs/nonrecursive-glob-match` | BlueOak-1.0.0 | ESLint |
| `caniuse-lite` | CC-BY-4.0 | `eslint-plugin-react-hooks` |
| `lru-cache` | BlueOak-1.0.0 | `jsdom` |

As ferramentas de teste das telas são `jsdom`, `@testing-library/react`, `@testing-library/dom` e `@testing-library/user-event`, todas MIT. Os pacotes que vêm com elas são MIT, exceto: `aria-query` e `xml-name-validator` (Apache-2.0), `entities` e `webidl-conversions` (BSD-2-Clause), `tough-cookie` (BSD-3-Clause), `saxes` (ISC) e o `lru-cache` da tabela acima.
