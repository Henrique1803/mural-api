import { CheckCircle2, Info, TriangleAlert, X } from 'lucide-react'
import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react'
import { cx } from '../lib/formato'

type Tipo = 'sucesso' | 'erro' | 'info'
type Toast = { id: number; tipo: Tipo; titulo: string; texto?: string }
type Api = (tipo: Tipo, titulo: string, texto?: string) => void

const Contexto = createContext<Api>(() => {})

export function useToast() {
  return useContext(Contexto)
}

let proximo = 1

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])

  const remover = useCallback((id: number) => setToasts((t) => t.filter((x) => x.id !== id)), [])
  const mostrar = useCallback<Api>(
    (tipo, titulo, texto) => {
      const id = proximo++
      setToasts((t) => [...t.slice(-3), { id, tipo, titulo, texto }])
      window.setTimeout(() => remover(id), tipo === 'erro' ? 6000 : 3500)
    },
    [remover],
  )
  const valor = useMemo(() => mostrar, [mostrar])

  return (
    <Contexto.Provider value={valor}>
      {children}
      <div
        aria-live="polite"
        className="pointer-events-none fixed inset-x-0 bottom-20 z-50 flex flex-col items-center gap-2 px-4 sm:bottom-auto sm:top-20 sm:right-4 sm:left-auto sm:items-end"
      >
        {toasts.map((t) => {
          const Icone = t.tipo === 'sucesso' ? CheckCircle2 : t.tipo === 'erro' ? TriangleAlert : Info
          return (
            <div
              key={t.id}
              role={t.tipo === 'erro' ? 'alert' : 'status'}
              className="pointer-events-auto flex w-full max-w-sm animate-entrar items-start gap-3 rounded-2xl border border-slate-200 bg-white/95 p-3.5 shadow-lg shadow-slate-900/10 backdrop-blur dark:border-slate-700 dark:bg-slate-900/95"
            >
              <Icone
                className={cx(
                  'mt-0.5 size-5 shrink-0',
                  t.tipo === 'sucesso' && 'text-emerald-500',
                  t.tipo === 'erro' && 'text-rose-500',
                  t.tipo === 'info' && 'text-indigo-500',
                )}
              />
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold">{t.titulo}</p>
                {t.texto && <p className="mt-0.5 text-sm text-slate-600 dark:text-slate-400">{t.texto}</p>}
              </div>
              <button
                onClick={() => remover(t.id)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600 dark:hover:bg-slate-800"
                aria-label="Fechar aviso"
              >
                <X className="size-4" />
              </button>
            </div>
          )
        })}
      </div>
    </Contexto.Provider>
  )
}
