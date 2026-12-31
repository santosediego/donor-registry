/** Texts for when the server does not answer as it should. */
export const SERVER_PROBLEMS = {
  unavailable: {
    title: 'Servidor fora do ar',
    text: 'Não foi possível falar com o servidor. Aguarde um instante e tente de novo.',
  },
  invalid: {
    title: 'Resposta inesperada',
    text: 'O servidor respondeu de um jeito que esta página não entende. Tente de novo em instantes.',
  },
  proxyLimit: {
    title: 'Muitos pedidos seguidos',
    text: 'Espere alguns segundos.',
  },
  busy: {
    title: 'O servidor está ocupado verificando senhas',
    text: 'Tente de novo em alguns segundos.',
  },
}
