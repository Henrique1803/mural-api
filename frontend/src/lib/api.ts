export type ProblemDetail = {
  title?: string
  status?: number
  detail?: string
  campos?: string[]
}

export type Recado = { id: number; autor: string; conteudo: string; criadoEm: string }
export type Usuario = { id: string; username: string; roles: string[] }
export type LoginResponse = { accessToken: string; expiresIn: number }

type Metodo = 'GET' | 'POST' | 'DELETE'

const BASE = (import.meta.env.VITE_API_URL as string | undefined) ?? '/api'

let aoSessaoInvalida: (() => void) | null = null

/** Chamado pelo AuthProvider para encerrar a sessão quando o servidor recusar o token. */
export function aoInvalidarSessao(callback: (() => void) | null) {
  aoSessaoInvalida = callback
}

export class ApiError extends Error {
  readonly status: number
  readonly problema?: ProblemDetail

  constructor(status: number, problema?: ProblemDetail) {
    super(mensagemPadrao(status, problema))
    this.status = status
    this.problema = problema
  }

  get campos(): string[] {
    return this.problema?.campos ?? []
  }
}

function mensagemPadrao(status: number, problema?: ProblemDetail): string {
  switch (status) {
    case 0:
      return 'Não foi possível conectar ao servidor. Tente novamente em instantes.'
    case 400:
      return 'Confira os dados informados.'
    case 401:
      return problema?.detail ?? 'Usuário ou senha incorretos.'
    case 403:
      return 'Você não tem permissão para isso.'
    case 404:
      return 'Não encontrado.'
    case 409:
      return 'Esse nome de usuário já está em uso.'
    default:
      return 'Algo deu errado. Tente novamente.'
  }
}

async function chamar<T>(metodo: Metodo, caminho: string, corpo?: unknown, token?: string): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (corpo !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  let resposta: Response
  try {
    resposta = await fetch(BASE + caminho, {
      method: metodo,
      headers,
      body: corpo !== undefined ? JSON.stringify(corpo) : undefined,
    })
  } catch {
    throw new ApiError(0)
  }

  const texto = await resposta.text()
  let json: unknown = null
  try {
    json = texto ? JSON.parse(texto) : null
  } catch {
    json = null
  }

  if (!resposta.ok) {
    // Token expirado ou inválido: encerra a sessão
    if (resposta.status === 401 && token) aoSessaoInvalida?.()
    throw new ApiError(resposta.status, (json as ProblemDetail | null) ?? undefined)
  }
  return json as T
}

export const api = {
  cadastrar: (username: string, senha: string) => chamar<Usuario>('POST', '/usuarios', { username, senha }),
  login: (username: string, senha: string) => chamar<LoginResponse>('POST', '/login', { username, senha }),
  listarRecados: (token: string, pagina: number, tamanho: number) =>
    chamar<Recado[]>('GET', `/recados?pagina=${pagina}&tamanho=${tamanho}`, undefined, token),
  buscarRecado: (token: string, id: number) => chamar<Recado>('GET', `/recados/${id}`, undefined, token),
  publicarRecado: (token: string, conteudo: string) => chamar<Recado>('POST', '/recados', { conteudo }, token),
  excluirRecado: (token: string, id: number) => chamar<null>('DELETE', `/recados/${id}`, undefined, token),
  listarUsuarios: (token: string) => chamar<Usuario[]>('GET', '/usuarios', undefined, token),
}
