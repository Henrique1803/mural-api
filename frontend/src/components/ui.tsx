import { Loader2, X } from 'lucide-react'
import { useEffect, useRef, type ButtonHTMLAttributes, type ReactNode } from 'react'
import { cx, matiz } from '../lib/formato'

type Variante = 'primario' | 'secundario' | 'fantasma' | 'perigo'

export function Botao({
  variante = 'primario',
  carregando,
  className,
  children,
  disabled,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variante?: Variante; carregando?: boolean }) {
  return (
    <button
      {...props}
      disabled={disabled || carregando}
      className={cx(
        'inline-flex items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition active:scale-[.98] disabled:cursor-not-allowed disabled:opacity-50 disabled:active:scale-100',
        variante === 'primario' &&
          'bg-indigo-600 text-white shadow-sm shadow-indigo-600/30 hover:bg-indigo-500 dark:bg-indigo-500 dark:hover:bg-indigo-400',
        variante === 'secundario' &&
          'border border-slate-200 bg-white text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800',
        variante === 'fantasma' &&
          'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800',
        variante === 'perigo' && 'bg-rose-600 text-white shadow-sm shadow-rose-600/30 hover:bg-rose-500',
        className,
      )}
    >
      {carregando && <Loader2 className="size-4 animate-spin" />}
      {children}
    </button>
  )
}

export function Avatar({ nome, tamanho = 'md' }: { nome: string; tamanho?: 'sm' | 'md' | 'lg' }) {
  const h = matiz(nome)
  return (
    <span
      aria-hidden
      className={cx(
        'inline-flex shrink-0 items-center justify-center rounded-full font-bold text-white uppercase ring-2 ring-white dark:ring-slate-900',
        tamanho === 'sm' && 'size-7 text-xs',
        tamanho === 'md' && 'size-9 text-sm',
        tamanho === 'lg' && 'size-12 text-base',
      )}
      style={{ background: `linear-gradient(135deg, hsl(${h} 70% 55%), hsl(${(h + 40) % 360} 70% 45%))` }}
    >
      {nome.slice(0, 2)}
    </span>
  )
}

export function Selo({ children, cor = 'slate' }: { children: ReactNode; cor?: 'slate' | 'indigo' | 'amber' | 'emerald' | 'rose' }) {
  return (
    <span
      className={cx(
        'inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold tracking-wide uppercase',
        cor === 'slate' && 'bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300',
        cor === 'indigo' && 'bg-indigo-100 text-indigo-700 dark:bg-indigo-500/15 dark:text-indigo-300',
        cor === 'amber' && 'bg-amber-100 text-amber-800 dark:bg-amber-500/15 dark:text-amber-300',
        cor === 'emerald' && 'bg-emerald-100 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300',
        cor === 'rose' && 'bg-rose-100 text-rose-700 dark:bg-rose-500/15 dark:text-rose-300',
      )}
    >
      {children}
    </span>
  )
}

export function Cartao({ className, children }: { className?: string; children: ReactNode }) {
  return (
    <div
      className={cx(
        'rounded-2xl border border-slate-200/80 bg-white shadow-sm shadow-slate-900/[.03] dark:border-slate-800 dark:bg-slate-900',
        className,
      )}
    >
      {children}
    </div>
  )
}

export function Modal({
  aberto,
  aoFechar,
  titulo,
  children,
  largura = 'max-w-lg',
}: {
  aberto: boolean
  aoFechar: () => void
  titulo: ReactNode
  children: ReactNode
  largura?: string
}) {
  const ref = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!aberto) return
    const tecla = (e: KeyboardEvent) => e.key === 'Escape' && aoFechar()
    document.addEventListener('keydown', tecla)
    document.body.style.overflow = 'hidden'
    ref.current?.focus()
    return () => {
      document.removeEventListener('keydown', tecla)
      document.body.style.overflow = ''
    }
  }, [aberto, aoFechar])

  if (!aberto) return null
  return (
    <div className="fixed inset-0 z-40 flex items-end justify-center sm:items-center sm:p-4">
      <div className="absolute inset-0 animate-surgir bg-slate-950/50 backdrop-blur-sm" onClick={aoFechar} />
      <div
        ref={ref}
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        className={cx(
          'relative w-full animate-entrar rounded-t-3xl bg-white shadow-2xl outline-none sm:rounded-3xl dark:bg-slate-900',
          largura,
        )}
      >
        <div className="flex items-center justify-between gap-4 border-b border-slate-100 px-5 py-4 dark:border-slate-800">
          <h2 className="text-base font-semibold">{titulo}</h2>
          <button
            onClick={aoFechar}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600 dark:hover:bg-slate-800"
            aria-label="Fechar"
          >
            <X className="size-5" />
          </button>
        </div>
        <div className="max-h-[75vh] overflow-y-auto p-5">{children}</div>
      </div>
    </div>
  )
}

export function EstadoVazio({ icone, titulo, texto, acao }: { icone: ReactNode; titulo: string; texto?: ReactNode; acao?: ReactNode }) {
  return (
    <div className="flex flex-col items-center px-6 py-14 text-center">
      <div className="mb-4 flex size-14 items-center justify-center rounded-2xl bg-slate-100 text-slate-400 dark:bg-slate-800 dark:text-slate-500">
        {icone}
      </div>
      <p className="font-semibold">{titulo}</p>
      {texto && <p className="mt-1 max-w-sm text-sm text-slate-500 dark:text-slate-400">{texto}</p>}
      {acao && <div className="mt-5">{acao}</div>}
    </div>
  )
}

export function Campo({
  rotulo,
  erro,
  dica,
  children,
  id,
}: {
  rotulo: string
  erro?: string
  dica?: ReactNode
  children: ReactNode
  id: string
}) {
  return (
    <div>
      <label htmlFor={id} className="mb-1.5 block text-sm font-medium text-slate-700 dark:text-slate-300">
        {rotulo}
      </label>
      {children}
      {erro ? (
        <p className="mt-1.5 text-xs font-medium text-rose-600 dark:text-rose-400">{erro}</p>
      ) : (
        dica && <div className="mt-1.5 text-xs text-slate-500 dark:text-slate-400">{dica}</div>
      )}
    </div>
  )
}

export const estiloEntrada = (comErro?: boolean) =>
  cx(
    'w-full rounded-xl border bg-white px-3.5 py-2.5 text-sm transition placeholder:text-slate-400 focus:ring-4 focus:outline-none dark:bg-slate-950',
    comErro
      ? 'border-rose-300 focus:border-rose-400 focus:ring-rose-500/15 dark:border-rose-500/50'
      : 'border-slate-200 focus:border-indigo-400 focus:ring-indigo-500/15 dark:border-slate-700 dark:focus:border-indigo-500',
  )
