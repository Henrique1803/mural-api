import { Check, Copy, Lock, RefreshCw, Search, Users, WifiOff } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useSessao } from '../auth/AuthContext'
import { Avatar, Botao, Cartao, EstadoVazio, Selo, estiloEntrada } from '../components/ui'
import { ApiError, api, type Usuario } from '../lib/api'
import { cx } from '../lib/formato'

function CopiarId({ id }: { id: string }) {
  const [copiado, setCopiado] = useState(false)
  return (
    <button
      onClick={async () => {
        await navigator.clipboard.writeText(id)
        setCopiado(true)
        window.setTimeout(() => setCopiado(false), 1500)
      }}
      title="Copiar UUID"
      className="inline-flex max-w-full items-center gap-1.5 rounded-lg px-1.5 py-1 font-mono text-xs text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
    >
      <span className="truncate">{id}</span>
      {copiado ? <Check className="size-3.5 shrink-0 text-emerald-500" /> : <Copy className="size-3.5 shrink-0" />}
    </button>
  )
}

export function Usuarios() {
  const { sessao } = useSessao()
  const [usuarios, setUsuarios] = useState<Usuario[] | null>(null)
  const [erro, setErro] = useState<ApiError | null>(null)
  const [carregando, setCarregando] = useState(true)
  const [busca, setBusca] = useState('')

  const carregar = useCallback(async () => {
    setCarregando(true)
    setErro(null)
    try {
      setUsuarios(await api.listarUsuarios(sessao.token))
    } catch (e) {
      setErro(e instanceof ApiError ? e : new ApiError(0))
    } finally {
      setCarregando(false)
    }
  }, [sessao.token])

  useEffect(() => {
    carregar()
  }, [carregar])

  const filtrados = useMemo(
    () => (usuarios ?? []).filter((u) => u.username.toLowerCase().includes(busca.trim().toLowerCase())),
    [usuarios, busca],
  )

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-wrap items-end gap-3">
        <div className="mr-auto">
          <h1 className="text-xl font-bold tracking-tight">Usuários</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
Pessoas cadastradas no mural
          </p>
        </div>
        <Botao variante="secundario" onClick={carregar} aria-label="Atualizar" className="px-3">
          <RefreshCw className={cx('size-4', carregando && 'animate-spin')} />
        </Botao>
      </div>

      {erro?.status === 403 ? (
        <Cartao className="overflow-hidden">
          <div className="h-1 bg-gradient-to-r from-amber-400 to-rose-500" />
          <EstadoVazio
            icone={<Lock className="size-7" />}
            titulo="Acesso restrito"
            texto="Somente administradores podem ver a lista de usuários."
          />
        </Cartao>
      ) : erro ? (
        <Cartao>
          <EstadoVazio
            icone={<WifiOff className="size-7" />}
            titulo="Falha ao carregar"
            texto={erro.message}
            acao={<Botao onClick={carregar}>Tentar de novo</Botao>}
          />
        </Cartao>
      ) : (
        <Cartao className="overflow-hidden">
          <div className="flex flex-wrap items-center gap-3 border-b border-slate-100 p-4 dark:border-slate-800">
            <div className="relative min-w-0 flex-1 sm:max-w-xs">
              <Search className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-slate-400" />
              <input
                value={busca}
                onChange={(e) => setBusca(e.target.value)}
                placeholder="Filtrar por nome"
                aria-label="Filtrar usuários"
                className={cx(estiloEntrada(), 'pl-9')}
              />
            </div>
            {usuarios && (
              <span className="text-sm text-slate-500">
                {filtrados.length} de {usuarios.length}
              </span>
            )}
                      </div>

          {carregando && !usuarios ? (
            <div className="space-y-3 p-4">
              {[0, 1, 2].map((i) => (
                <div key={i} className="h-12 animate-pulse rounded-xl bg-slate-100 dark:bg-slate-800" />
              ))}
            </div>
          ) : filtrados.length === 0 ? (
            <EstadoVazio icone={<Users className="size-7" />} titulo="Nenhum usuário encontrado" />
          ) : (
            <>
              {/* Tabela no desktop */}
              <table className="hidden w-full text-sm md:table">
                <thead className="bg-slate-50 text-left text-xs font-semibold tracking-wide text-slate-500 uppercase dark:bg-slate-800/40">
                  <tr>
                    <th className="px-4 py-3">Usuário</th>
                    <th className="px-4 py-3">ID</th>
                    <th className="px-4 py-3">Perfis</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {filtrados.map((u) => (
                    <tr key={u.id} className="hover:bg-slate-50/60 dark:hover:bg-slate-800/30">
                      <td className="px-4 py-3">
                        <span className="flex items-center gap-3 font-medium">
                          <Avatar nome={u.username} tamanho="sm" />
                          {u.username}
                          {u.username === sessao.username && <Selo cor="indigo">você</Selo>}
                        </span>
                      </td>
                      <td className="max-w-56 px-4 py-3">
                        <CopiarId id={u.id} />
                      </td>
                      <td className="px-4 py-3">
                        <span className="flex gap-1.5">
                          {u.roles.map((r) => (
                            <Selo key={r} cor={r === 'ADMIN' ? 'amber' : 'slate'}>
                              {r}
                            </Selo>
                          ))}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>

              {/* Lista no celular */}
              <ul className="divide-y divide-slate-100 md:hidden dark:divide-slate-800">
                {filtrados.map((u) => (
                  <li key={u.id} className="flex items-center gap-3 p-4">
                    <Avatar nome={u.username} />
                    <div className="min-w-0 flex-1">
                      <p className="flex items-center gap-2 font-medium">
                        {u.username}
                        {u.roles.map((r) => (
                          <Selo key={r} cor={r === 'ADMIN' ? 'amber' : 'slate'}>
                            {r}
                          </Selo>
                        ))}
                      </p>
                      <CopiarId id={u.id} />
                    </div>
                  </li>
                ))}
              </ul>
            </>
          )}
        </Cartao>
      )}
    </div>
  )
}
