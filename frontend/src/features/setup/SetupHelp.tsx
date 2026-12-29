import type { ReactNode } from 'react'

/** "Where do I find the code?". Each claim here was checked against the backend and the compose file. */
export function SetupHelp() {
  return (
    <section className="help">
      <h2>Onde encontro o código?</h2>
      <Topic title="Instalei com Docker" open>
        <p>
          Na pasta do projeto, rode <code>docker compose logs</code>. O código aparece em um quadro como este:
        </p>
        <div className="terminal" role="img" aria-label="Exemplo do quadro com o código de configuração no log">
          <span className="dim">============================================</span>
          {'\n Registro de Doadores · configuração inicial\n Código de configuração: '}
          <b>XXXX-XXXX</b>
          {'\n Abra o endereço do sistema e informe o código.\n'}
          <span className="dim">============================================</span>
        </div>
        <p>
          Se você definiu <code>SETUP_CODE</code> no <code>.env</code>, o quadro avisa que está usando o seu código e
          não o mostra.
        </p>
      </Topic>
      <Topic title="Instalei sem Docker">
        <p>
          O mesmo quadro aparece no log de inicialização, no local onde o sistema foi iniciado, logo depois da mensagem
          de que ele subiu.
        </p>
      </Topic>
      <Topic title="Não achei o quadro">
        <p>
          Quando o sistema gera o código, ele também fica salvo no arquivo <code>setup-code.txt</code>, na pasta de
          dados. O arquivo é apagado assim que o administrador é criado.
        </p>
        <p>
          Com Docker, leia o arquivo com <code>docker compose exec app cat /app/data/setup-code.txt</code>. Sem Docker,
          a pasta é a <code>data</code>, dentro de onde o sistema foi iniciado, ou a indicada em{' '}
          <code>APP_DATA_DIR</code>.
        </p>
        <p>
          Se preferir escolher o código, defina <code>SETUP_CODE</code> no arquivo <code>.env</code> antes de iniciar,
          com 8 caracteres no formato XXXX-XXXX, sem 0, O, 1, I nem L. Um valor inválido impede o sistema de subir.
          Esse código não muda quando o sistema reinicia.
        </p>
      </Topic>
    </section>
  )
}

function Topic({ title, open, children }: { title: string; open?: boolean; children: ReactNode }) {
  return (
    <details className="how" open={open}>
      <summary>
        {title}
        <svg className="icon chevron" width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
          <path d="m6 9 6 6 6-6" />
        </svg>
      </summary>
      <div className="how-body">{children}</div>
    </details>
  )
}
