import {
  ChevronLeft,
  ChevronRight,
  Clock,
  Hash,
  Inbox,
  Maximize2,
  RefreshCw,
  SearchX,
  Send,
  Trash2,
  Type,
  WifiOff,
} from 'lucide-react'
import { useCallback, useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import { useSessao } from '../auth/AuthContext'
import { useToast } from '../components/Toasts'
import { Avatar, Botao, Cartao, EstadoVazio, Modal, Selo } from '../components/ui'
import { ApiError, api, type Recado } from '../lib/api'
import { cx, dataCompleta, matiz, tempoRelativo } from '../lib/formato'
import { navegar } from '../lib/rota'

const LIMITE = 280
const TAMANHOS = [5, 10, 20, 50]

function AnelContador({ usados }: { usados: number }) {
  const r = 9
  const c = 2 * Math.PI * r
  const fracao = Math.min(usados / LIMITE, 1)
  const restante = LIMITE - usados
  const cor = restante < 0 ? 'text-rose-500' : restante <= 20 ? 'text-amber-500' : 'text-indigo-500'
  return (
    <span className="flex items-center gap-2">
      {restante <= 20 && (
        <span className={cx('text-xs font-semibold tabular-nums', restante < 0 ? 'text-rose-500' : 'text-amber-600')}>
          {restante}
        </span>
      )}
      <svg viewBox="0 0 24 24" className="size-6 -rotate-90" aria-label={`${usados} de ${LIMITE} caracteres`}>
        <circle cx="12" cy="12" r={r} className="fill-none stroke-slate-200 dark:stroke-slate-700" strokeWidth="2.5" />
        <circle
          cx="12"
          cy="12"
          r={r}
          className={cx('fill-none stroke-current transition-all', cor)}
          strokeWidth="2.5"
          strokeDasharray={c}
          strokeDashoffset={c * (1 - fracao)}
          strokeLinecap="round"
        />
      </svg>
    </span>
  )
}

function Compositor({ aoPublicar }: { aoPublicar: (r: Recado) => void }) {
  const { sessao } = useSessao()
  const toast = useToast()
  const [texto, setTexto] = useState('')
  const [enviando, setEnviando] = useState(false)
  const ref = useRef<HTMLTextAreaElement>(null)

  useEffect(() => {
    const el = ref.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = `${el.scrollHeight}px`
  }, [texto])

  const valido = texto.trim().length > 0 && texto.length <= LIMITE

  const publicar = async (e?: FormEvent) => {
    e?.preventDefault()
    if (!valido || enviando) return
    setEnviando(true)
    try {
      const recado = await api.publicarRecado(sessao.token, texto)
      setTexto('')
      aoPublicar(recado)
      toast('sucesso', 'Recado publicado', 'Ele já aparece no mural.')
    } catch (erro) {
      toast('erro', 'Não foi possível publicar', erro instanceof ApiError ? erro.message : undefined)
    } finally {
      setEnviando(false)
    }
  }

  const atalho = (e: KeyboardEvent) => {
    if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) publicar()
  }

  return (
    <Cartao className="p-4 sm:p-5">
      <form onSubmit={publicar} className="flex gap-3 sm:gap-4">
        <Avatar nome={sessao.username} />
        <div className="min-w-0 flex-1">
          <label htmlFor="novo-recado" className="sr-only">
            Novo recado
          </label>
          <textarea
            id="novo-recado"
            ref={ref}
            rows={2}
            value={texto}
            onChange={(e) => setTexto(e.target.value)}
            onKeyDown={atalho}
            placeholder={`No que está pensando, ${sessao.username}?`}
            className="block w-full resize-none border-0 bg-transparent py-1.5 text-[15px] leading-relaxed placeholder:text-slate-400 focus:ring-0 focus:outline-none"
          />
          <div className="mt-3 flex items-center justify-between gap-3 border-t border-slate-100 pt-3 dark:border-slate-800">
            <span className="hidden text-xs text-slate-400 sm:inline">
              <kbd className="rounded border border-slate-200 px-1 font-sans dark:border-slate-700">Ctrl</kbd> +{' '}
              <kbd className="rounded border border-slate-200 px-1 font-sans dark:border-slate-700">Enter</kbd> para
              publicar
            </span>
            <div className="ml-auto flex items-center gap-3">
              {texto.length > 0 && <AnelContador usados={texto.length} />}
              <Botao type="submit" disabled={!valido} carregando={enviando} className="px-5">
                {!enviando && <Send className="size-4" />}
                Publicar
              </Botao>
            </div>
          </div>
        </div>
      </form>
    </Cartao>
  )
}

function CartaoRecado({
  recado,
  podeExcluir,
  ehMeu,
  aoExcluir,
}: {
  recado: Recado
  podeExcluir: boolean
  ehMeu: boolean
  aoExcluir: (r: Recado) => void
}) {
  const h = matiz(recado.autor)
  return (
    <article className="group animate-entrar">
      <Cartao className="relative overflow-hidden transition hover:-translate-y-0.5 hover:shadow-md hover:shadow-slate-900/5">
        <span
          aria-hidden
          className="absolute inset-x-0 top-0 h-1"
          style={{ background: `linear-gradient(90deg, hsl(${h} 70% 55%), hsl(${(h + 40) % 360} 70% 55%))` }}
        />
        <div className="p-4 pt-5">
          <header className="flex items-center gap-3">
            <Avatar nome={recado.autor} tamanho="sm" />
            <div className="min-w-0 flex-1">
              <p className="flex items-center gap-1.5 truncate text-sm font-semibold">
                {recado.autor}
                {ehMeu && <Selo cor="indigo">você</Selo>}
              </p>
              <p className="text-xs text-slate-500 dark:text-slate-400" title={dataCompleta(recado.criadoEm)}>
                {tempoRelativo(recado.criadoEm)}
              </p>
            </div>
          </header>
          <p className="mt-3 text-[15px] leading-relaxed break-words whitespace-pre-wrap text-slate-700 dark:text-slate-200">
            {recado.conteudo}
          </p>
          <footer className="mt-3 flex items-center gap-1 border-t border-slate-100 pt-2.5 dark:border-slate-800">
            <span className="mr-auto font-mono text-xs text-slate-400">#{recado.id}</span>
            <button
              onClick={() => navegar(`/recados/${recado.id}`)}
              className="inline-flex items-center gap-1.5 rounded-lg px-2 py-1.5 text-xs font-medium text-slate-500 hover:bg-slate-100 hover:text-slate-700 dark:hover:bg-slate-800 dark:hover:text-slate-200"
            >
              <Maximize2 className="size-3.5" /> Detalhes
            </button>
            {podeExcluir && (
              <button
                onClick={() => aoExcluir(recado)}
                className="inline-flex items-center gap-1.5 rounded-lg px-2 py-1.5 text-xs font-medium text-slate-500 hover:bg-rose-50 hover:text-rose-600 dark:hover:bg-rose-500/10"
              >
                <Trash2 className="size-3.5" /> Excluir
              </button>
            )}
          </footer>
        </div>
      </Cartao>
    </article>
  )
}

function Esqueleto() {
  return (
    <div className="grid items-start gap-4 md:grid-cols-2 xl:grid-cols-3">
      {[96, 140, 112, 128, 100, 150].map((altura, i) => (
        <div key={i}>
          <Cartao className="animate-pulse p-4">
            <div className="flex items-center gap-3">
              <div className="size-7 rounded-full bg-slate-200 dark:bg-slate-800" />
              <div className="h-3 w-24 rounded bg-slate-200 dark:bg-slate-800" />
            </div>
            <div className="mt-4 rounded-lg bg-slate-100 dark:bg-slate-800/60" style={{ height: altura - 40 }} />
          </Cartao>
        </div>
      ))}
    </div>
  )
}

function DetalheRecado({ id, aoFechar }: { id: number; aoFechar: () => void }) {
  const { sessao } = useSessao()
  const [estado, setEstado] = useState<{ recado?: Recado; erro?: ApiError; carregando: boolean }>({ carregando: true })

  useEffect(() => {
    let ativo = true
    api
      .buscarRecado(sessao.token, id)
      .then((recado) => ativo && setEstado({ recado, carregando: false }))
      .catch((erro) => ativo && setEstado({ erro: erro instanceof ApiError ? erro : new ApiError(0), carregando: false }))
    return () => {
      ativo = false
    }
  }, [id, sessao.token])

  return (
    <Modal aberto aoFechar={aoFechar} titulo={`Recado #${id}`}>
      {estado.carregando && <div className="h-32 animate-pulse rounded-xl bg-slate-100 dark:bg-slate-800" />}
      {estado.erro && (
        <EstadoVazio
          icone={<SearchX className="size-7" />}
          titulo={estado.erro.status === 404 ? 'Recado não encontrado' : 'Falha ao carregar'}
          texto={
            estado.erro.status === 404
              ? 'Ele pode ter sido excluído pelo autor.'
              : estado.erro.message
          }
        />
      )}
      {estado.recado && (
        <div className="space-y-5">
          <div className="flex items-center gap-3">
            <Avatar nome={estado.recado.autor} tamanho="lg" />
            <div>
              <p className="font-semibold">{estado.recado.autor}</p>
              <p className="text-sm text-slate-500 dark:text-slate-400">{tempoRelativo(estado.recado.criadoEm)}</p>
            </div>
          </div>
          <p className="rounded-2xl bg-slate-50 p-4 text-[15px] leading-relaxed break-words whitespace-pre-wrap dark:bg-slate-800/60">
            {estado.recado.conteudo}
          </p>
          <dl className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-3">
            {[
              { icone: Hash, rotulo: 'ID', valor: String(estado.recado.id) },
              { icone: Clock, rotulo: 'Criado em', valor: dataCompleta(estado.recado.criadoEm) },
              { icone: Type, rotulo: 'Caracteres', valor: `${estado.recado.conteudo.length} de ${LIMITE}` },
            ].map(({ icone: Icone, rotulo, valor }) => (
              <div key={rotulo} className="rounded-xl border border-slate-100 p-3 dark:border-slate-800">
                <dt className="flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400">
                  <Icone className="size-3.5" /> {rotulo}
                </dt>
                <dd className="mt-1 font-medium">{valor}</dd>
              </div>
            ))}
          </dl>
        </div>
      )}
    </Modal>
  )
}

export function Mural({ idDetalhe }: { idDetalhe?: number }) {
  const { sessao, isAdmin } = useSessao()
  const toast = useToast()
  const [recados, setRecados] = useState<Recado[]>([])
  const [pagina, setPagina] = useState(0)
  const [tamanho, setTamanho] = useState(20)
  const [carregando, setCarregando] = useState(true)
  const [erro, setErro] = useState<ApiError | null>(null)
  const [paraExcluir, setParaExcluir] = useState<Recado | null>(null)
  const [excluindo, setExcluindo] = useState(false)

  const carregar = useCallback(async () => {
    setCarregando(true)
    setErro(null)
    try {
      setRecados(await api.listarRecados(sessao.token, pagina, tamanho))
    } catch (e) {
      setErro(e instanceof ApiError ? e : new ApiError(0))
    } finally {
      setCarregando(false)
    }
  }, [sessao.token, pagina, tamanho])

  useEffect(() => {
    carregar()
  }, [carregar])

  const confirmarExclusao = async () => {
    if (!paraExcluir) return
    setExcluindo(true)
    try {
      await api.excluirRecado(sessao.token, paraExcluir.id)
      setRecados((lista) => lista.filter((r) => r.id !== paraExcluir.id))
      toast('sucesso', 'Recado excluído', 'Ele não aparece mais no mural.')
      setParaExcluir(null)
    } catch (e) {
      toast(
        'erro',
        'Não foi possível excluir',
        e instanceof ApiError && e.status === 404 ? 'Ele já foi removido ou não pertence a você.' : undefined,
      )
    } finally {
      setExcluindo(false)
    }
  }

  const aoPublicar = (recado: Recado) => {
    if (pagina === 0) setRecados((lista) => [recado, ...lista].slice(0, tamanho))
    else setPagina(0)
  }

  const temProxima = recados.length === tamanho

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="mx-auto max-w-2xl">
        <Compositor aoPublicar={aoPublicar} />
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <div className="mr-auto">
          <h1 className="text-xl font-bold tracking-tight">Recados</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400">
            Mais recentes primeiro · {isAdmin ? 'como admin, você pode excluir qualquer recado' : 'você pode excluir os seus'}
          </p>
        </div>
        <label className="flex items-center gap-2 text-sm text-slate-500 dark:text-slate-400">
          Por página
          <select
            value={tamanho}
            onChange={(e) => {
              setTamanho(Number(e.target.value))
              setPagina(0)
            }}
            className="rounded-lg border border-slate-200 bg-white px-2 py-1.5 text-sm text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            {TAMANHOS.map((t) => (
              <option key={t}>{t}</option>
            ))}
          </select>
        </label>
        <Botao variante="secundario" onClick={carregar} aria-label="Atualizar" className="px-3">
          <RefreshCw className={cx('size-4', carregando && 'animate-spin')} />
        </Botao>
      </div>

      {carregando && recados.length === 0 ? (
        <Esqueleto />
      ) : erro ? (
        <Cartao>
          <EstadoVazio
            icone={<WifiOff className="size-7" />}
            titulo="Não foi possível carregar os recados"
            texto={erro.message}
            acao={<Botao onClick={carregar}>Tentar de novo</Botao>}
          />
        </Cartao>
      ) : recados.length === 0 ? (
        <Cartao>
          <EstadoVazio
            icone={<Inbox className="size-7" />}
            titulo={pagina === 0 ? 'O mural está vazio' : 'Nada nesta página'}
            texto={pagina === 0 ? 'Publique o primeiro recado usando o campo acima.' : 'Volte para a página anterior.'}
          />
        </Cartao>
      ) : (
        <div className={cx('grid items-start gap-4 transition-opacity md:grid-cols-2 xl:grid-cols-3', carregando && 'opacity-60')}>
          {recados.map((r) => (
            <CartaoRecado
              key={r.id}
              recado={r}
              ehMeu={r.autor === sessao.username}
              podeExcluir={isAdmin || r.autor === sessao.username}
              aoExcluir={setParaExcluir}
            />
          ))}
        </div>
      )}

      {(pagina > 0 || temProxima) && (
        <nav className="flex items-center justify-center gap-3" aria-label="Paginação">
          <Botao variante="secundario" disabled={pagina === 0 || carregando} onClick={() => setPagina((p) => p - 1)}>
            <ChevronLeft className="size-4" /> Anterior
          </Botao>
          <span className="min-w-24 text-center text-sm font-medium text-slate-500">Página {pagina + 1}</span>
          <Botao variante="secundario" disabled={!temProxima || carregando} onClick={() => setPagina((p) => p + 1)}>
            Próxima <ChevronRight className="size-4" />
          </Botao>
        </nav>
      )}

      <Modal aberto={!!paraExcluir} aoFechar={() => !excluindo && setParaExcluir(null)} titulo="Excluir recado">
        {paraExcluir && (
          <div className="space-y-5">
            <p className="text-sm text-slate-600 dark:text-slate-300">
              O recado <span className="font-mono font-semibold">#{paraExcluir.id}</span> de{' '}
              <span className="font-semibold">{paraExcluir.autor}</span> será removido permanentemente.
            </p>
            <blockquote className="line-clamp-4 rounded-xl border-l-4 border-slate-200 bg-slate-50 px-4 py-3 text-sm whitespace-pre-wrap dark:border-slate-700 dark:bg-slate-800/60">
              {paraExcluir.conteudo}
            </blockquote>
            <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
              <Botao variante="secundario" onClick={() => setParaExcluir(null)} disabled={excluindo}>
                Cancelar
              </Botao>
              <Botao variante="perigo" onClick={confirmarExclusao} carregando={excluindo}>
                {!excluindo && <Trash2 className="size-4" />} Excluir
              </Botao>
            </div>
          </div>
        )}
      </Modal>

      {idDetalhe !== undefined && <DetalheRecado id={idDetalhe} aoFechar={() => navegar('/mural')} />}
    </div>
  )
}
