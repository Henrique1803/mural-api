import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { useToast } from '../components/Toasts'
import { aoInvalidarSessao, api } from '../lib/api'
import { lerClaims, type ClaimsJwt } from '../lib/jwt'

type Sessao = { token: string; username: string; claims: ClaimsJwt; expiraEm: number }

type ContextoAuth = {
  sessao: Sessao | null
  isAdmin: boolean
  entrar: (username: string, senha: string) => Promise<void>
  sair: (motivo?: 'manual' | 'expirou' | 'invalida') => void
}

const Contexto = createContext<ContextoAuth | null>(null)

// A sessão dura enquanto a aba estiver aberta e o token for válido.
const CHAVE = 'mural.sessao'

function carregar(): Sessao | null {
  try {
    const salvo = sessionStorage.getItem(CHAVE)
    if (!salvo) return null
    const sessao = JSON.parse(salvo) as Sessao
    return sessao.expiraEm > Date.now() ? sessao : null
  } catch {
    return null
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessao, setSessao] = useState<Sessao | null>(carregar)
  const toast = useToast()

  const sessaoAtual = useRef(sessao)
  useEffect(() => {
    sessaoAtual.current = sessao
  }, [sessao])

  const sair = useCallback<ContextoAuth['sair']>(
    (motivo = 'manual') => {
      sessionStorage.removeItem(CHAVE)
      if (sessaoAtual.current) {
        if (motivo === 'expirou') toast('info', 'Sua sessão expirou', 'Entre novamente para continuar.')
        if (motivo === 'invalida') toast('info', 'Sua sessão expirou', 'Entre novamente para continuar.')
      }
      sessaoAtual.current = null
      setSessao(null)
    },
    [toast],
  )

  const entrar = useCallback(async (username: string, senha: string) => {
    const { accessToken, expiresIn } = await api.login(username, senha)
    const claims = lerClaims(accessToken)
    const expiraEm = claims.exp ? claims.exp * 1000 : Date.now() + expiresIn * 1000
    const nova = { token: accessToken, username, claims, expiraEm }
    sessionStorage.setItem(CHAVE, JSON.stringify(nova))
    setSessao(nova)
  }, [])

  useEffect(() => {
    aoInvalidarSessao(sessao ? () => sair('invalida') : null)
    if (!sessao) return
    const timer = window.setTimeout(() => sair('expirou'), Math.max(0, sessao.expiraEm - Date.now()))
    return () => window.clearTimeout(timer)
  }, [sessao, sair])

  const valor = useMemo<ContextoAuth>(
    () => ({
      sessao,
      isAdmin: (sessao?.claims.scope ?? '').split(' ').includes('ADMIN'),
      entrar,
      sair,
    }),
    [sessao, entrar, sair],
  )

  return <Contexto.Provider value={valor}>{children}</Contexto.Provider>
}

export function useAuth() {
  const contexto = useContext(Contexto)
  if (!contexto) throw new Error('useAuth fora do AuthProvider')
  return contexto
}

/** Para páginas autenticadas a sessão é garantida pelo App. */
export function useSessao() {
  const { sessao, ...resto } = useAuth()
  if (!sessao) throw new Error('useSessao sem sessão ativa')
  return { sessao, ...resto }
}
