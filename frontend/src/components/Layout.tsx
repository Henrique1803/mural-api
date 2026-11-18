import { LogOut, StickyNote, Users } from 'lucide-react'
import type { ReactNode } from 'react'
import { useSessao } from '../auth/AuthContext'
import { cx } from '../lib/formato'
import { Avatar, Selo } from './ui'

const itens = [
  { caminho: '/mural', rotulo: 'Mural', icone: StickyNote, somenteAdmin: false },
  { caminho: '/usuarios', rotulo: 'Usuários', icone: Users, somenteAdmin: true },
]

export function Logo() {
  return (
    <span className="flex items-center gap-2.5">
      <span className="flex size-9 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-500 to-violet-600 text-white shadow-md shadow-indigo-500/30">
        <StickyNote className="size-5" />
      </span>
      <span className="text-lg font-bold tracking-tight">Mural</span>
    </span>
  )
}

export function Layout({ rota, children }: { rota: string; children: ReactNode }) {
  const { sessao, isAdmin, sair } = useSessao()
  const visiveis = itens.filter((i) => !i.somenteAdmin || isAdmin)
  const ativo = (caminho: string) => rota.startsWith(caminho) || (caminho === '/mural' && rota.startsWith('/recados'))

  return (
    <div className={cx('fundo-mural min-h-dvh sm:pb-10', visiveis.length > 1 ? 'pb-24' : 'pb-10')}>
      <header className="sticky top-0 z-30 border-b border-slate-200/70 bg-white/80 backdrop-blur-xl dark:border-slate-800/70 dark:bg-slate-950/80">
        <div className="mx-auto flex h-16 max-w-6xl items-center gap-4 px-4 sm:px-6">
          <a href="#/mural" className="shrink-0">
            <Logo />
          </a>

          {visiveis.length > 1 && (
            <nav className="ml-4 hidden items-center gap-1 sm:flex">
              {visiveis.map(({ caminho, rotulo, icone: Icone }) => (
                <a
                  key={caminho}
                  href={`#${caminho}`}
                  className={cx(
                    'inline-flex items-center gap-2 rounded-xl px-3 py-2 text-sm font-medium transition',
                    ativo(caminho)
                      ? 'bg-indigo-50 text-indigo-700 dark:bg-indigo-500/10 dark:text-indigo-300'
                      : 'text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800/70',
                  )}
                >
                  <Icone className="size-4" />
                  {rotulo}
                </a>
              ))}
            </nav>
          )}

          <div className="ml-auto flex items-center gap-2.5">
            <Avatar nome={sessao.username} tamanho="sm" />
            <div className="hidden leading-tight sm:block">
              <p className="max-w-40 truncate text-sm font-semibold">{sessao.username}</p>
              {isAdmin && <Selo cor="amber">admin</Selo>}
            </div>
            <button
              onClick={() => sair()}
              title="Sair"
              aria-label="Sair"
              className="ml-1 rounded-xl p-2 text-slate-500 transition hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-500/10"
            >
              <LogOut className="size-4" />
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-4 py-6 sm:px-6 sm:py-8">{children}</main>

      {/* Navegação inferior no celular (só quando há mais de uma seção) */}
      {visiveis.length > 1 && (
        <nav className="fixed inset-x-0 bottom-0 z-30 border-t border-slate-200 bg-white/90 pb-[env(safe-area-inset-bottom)] backdrop-blur-xl sm:hidden dark:border-slate-800 dark:bg-slate-950/90">
          <div className="grid" style={{ gridTemplateColumns: `repeat(${visiveis.length}, minmax(0, 1fr))` }}>
            {visiveis.map(({ caminho, rotulo, icone: Icone }) => (
              <a
                key={caminho}
                href={`#${caminho}`}
                className={cx(
                  'flex flex-col items-center gap-1 py-2.5 text-[11px] font-medium',
                  ativo(caminho) ? 'text-indigo-600 dark:text-indigo-400' : 'text-slate-500',
                )}
              >
                <Icone className="size-5" />
                {rotulo}
              </a>
            ))}
          </div>
        </nav>
      )}
    </div>
  )
}
