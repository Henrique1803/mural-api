import { Check, Eye, EyeOff, KeyRound, MessageSquareText, Sparkles, Trash2, UserPlus, Users } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useAuth } from '../auth/AuthContext'
import { Logo } from '../components/Layout'
import { useToast } from '../components/Toasts'
import { Botao, Campo, estiloEntrada } from '../components/ui'
import { ApiError, api } from '../lib/api'
import { cx } from '../lib/formato'

type Aba = 'entrar' | 'cadastrar'

// Dicas exibidas enquanto a pessoa digita; a validação definitiva é feita pelo servidor.
const regrasUsuario = [
  { texto: '3 a 30 caracteres', ok: (u: string) => u.length >= 3 && u.length <= 30 },
  { texto: 'letras, números, _ . -', ok: (u: string) => u.length > 0 && /^[a-zA-Z0-9_.-]+$/.test(u) },
]
const regrasSenha = [{ texto: '8 a 72 caracteres', ok: (s: string) => s.length >= 8 && s.length <= 72 }]

function Regras({ regras, valor }: { regras: { texto: string; ok: (v: string) => boolean }[]; valor: string }) {
  return (
    <ul className="flex flex-wrap gap-x-3 gap-y-1">
      {regras.map((r) => {
        const ok = r.ok(valor)
        return (
          <li key={r.texto} className={cx('inline-flex items-center gap-1', ok && 'text-emerald-600 dark:text-emerald-400')}>
            <Check className={cx('size-3.5', !ok && 'opacity-30')} />
            {r.texto}
          </li>
        )
      })}
    </ul>
  )
}

const nomesCampos: Record<string, string> = { username: 'Usuário', senha: 'Senha' }

export function Acesso() {
  const { entrar } = useAuth()
  const toast = useToast()
  const [aba, setAba] = useState<Aba>('entrar')
  const [username, setUsername] = useState('')
  const [senha, setSenha] = useState('')
  const [verSenha, setVerSenha] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [erroGeral, setErroGeral] = useState<string | null>(null)
  const [errosCampos, setErrosCampos] = useState<string[]>([])

  const trocarAba = (nova: Aba) => {
    setAba(nova)
    setErroGeral(null)
    setErrosCampos([])
  }

  const enviar = async (e: FormEvent) => {
    e.preventDefault()
    setEnviando(true)
    setErroGeral(null)
    setErrosCampos([])
    try {
      if (aba === 'cadastrar') {
        await api.cadastrar(username, senha)
        toast('sucesso', 'Conta criada', `Bem-vindo(a), ${username}! Entrando…`)
      }
      await entrar(username, senha)
    } catch (erro) {
      if (erro instanceof ApiError) {
        setErrosCampos(erro.campos)
        setErroGeral(
          erro.status === 400 && erro.campos.length
            ? `Revise: ${erro.campos.map((c) => nomesCampos[c] ?? c).join(', ')}.`
            : erro.message,
        )
      } else {
        setErroGeral('Erro inesperado.')
      }
    } finally {
      setEnviando(false)
    }
  }

  const mensagensCampos: Record<string, string> = {
    username: aba === 'cadastrar' ? 'Use de 3 a 30 caracteres: letras, números, _ . -' : 'Informe o usuário.',
    senha: aba === 'cadastrar' ? 'Use de 8 a 72 caracteres.' : 'Informe a senha.',
  }
  const erroCampo = (campo: string) => (errosCampos.includes(campo) ? mensagensCampos[campo] : undefined)
  const limparErro = (campo: string) => setErrosCampos((c) => c.filter((x) => x !== campo))

  return (
    <div className="grid min-h-dvh lg:grid-cols-[1.1fr_1fr]">
      {/* Painel de apresentação */}
      <aside className="relative hidden overflow-hidden bg-gradient-to-br from-indigo-600 via-violet-600 to-fuchsia-600 p-12 text-white lg:flex lg:flex-col">
        <div className="absolute -top-24 -right-24 size-96 rounded-full bg-white/10 blur-3xl" />
        <div className="absolute -bottom-32 -left-20 size-[28rem] rounded-full bg-fuchsia-400/20 blur-3xl" />
        <div className="relative flex items-center gap-2.5">
          <span className="flex size-10 items-center justify-center rounded-xl bg-white/15 ring-1 ring-white/25 backdrop-blur">
            <Sparkles className="size-5" />
          </span>
          <span className="text-xl font-bold tracking-tight">Mural</span>
        </div>

        <div className="relative my-auto max-w-md">
          <h1 className="text-4xl leading-tight font-bold tracking-tight">Deixe seu recado no mural.</h1>
          <p className="mt-4 text-lg text-indigo-100">
            Mensagens curtas, de até 280 caracteres, para todo mundo ver. Crie sua conta e comece a publicar.
          </p>

          <div className="mt-10 space-y-3">
            {[
              { icone: MessageSquareText, titulo: 'Publique em segundos', texto: 'Escreva e publique direto do mural.' },
              { icone: Users, titulo: 'Veja o que todos postaram', texto: 'Recados mais recentes primeiro.' },
              { icone: Trash2, titulo: 'Seus recados, suas regras', texto: 'Remova o que você publicou quando quiser.' },
            ].map(({ icone: Icone, titulo, texto }) => (
              <div key={titulo} className="flex gap-3 rounded-2xl bg-white/10 p-4 ring-1 ring-white/15 backdrop-blur">
                <Icone className="mt-0.5 size-5 shrink-0 text-indigo-200" />
                <div>
                  <p className="font-semibold">{titulo}</p>
                  <p className="text-sm text-indigo-100">{texto}</p>
                </div>
              </div>
            ))}
          </div>
        </div>

      </aside>

      {/* Formulário */}
      <section className="fundo-mural flex flex-col px-4 py-8 sm:px-8">
        <div className="lg:hidden">
          <Logo />
        </div>

        <div className="mx-auto my-auto w-full max-w-sm animate-entrar py-10">
          <h2 className="text-2xl font-bold tracking-tight">
            {aba === 'entrar' ? 'Bem-vindo de volta' : 'Crie sua conta'}
          </h2>
          <p className="mt-1.5 text-sm text-slate-500 dark:text-slate-400">
            {aba === 'entrar' ? 'Entre para ver e publicar recados.' : 'Leva menos de um minuto.'}
          </p>

          <div
            role="tablist"
            className="mt-6 grid grid-cols-2 rounded-xl bg-slate-100 p-1 text-sm font-semibold dark:bg-slate-800/80"
          >
            {(['entrar', 'cadastrar'] as const).map((a) => (
              <button
                key={a}
                role="tab"
                aria-selected={aba === a}
                onClick={() => trocarAba(a)}
                className={cx(
                  'rounded-lg py-2 transition',
                  aba === a
                    ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-950 dark:text-white'
                    : 'text-slate-500 hover:text-slate-700 dark:text-slate-400',
                )}
              >
                {a === 'entrar' ? 'Entrar' : 'Cadastrar'}
              </button>
            ))}
          </div>

          <form onSubmit={enviar} className="mt-6 space-y-4" noValidate>
            <Campo
              id="username"
              rotulo="Usuário"
              erro={erroCampo('username')}
              dica={aba === 'cadastrar' && <Regras regras={regrasUsuario} valor={username} />}
            >
              <input
                id="username"
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                value={username}
                onChange={(e) => {
                  setUsername(e.target.value)
                  limparErro('username')
                }}
                className={estiloEntrada(!!erroCampo('username'))}
                placeholder="ex.: maria"
              />
            </Campo>

            <Campo
              id="senha"
              rotulo="Senha"
              erro={erroCampo('senha')}
              dica={aba === 'cadastrar' && <Regras regras={regrasSenha} valor={senha} />}
            >
              <div className="relative">
                <input
                  id="senha"
                  type={verSenha ? 'text' : 'password'}
                  autoComplete={aba === 'entrar' ? 'current-password' : 'new-password'}
                  value={senha}
                  onChange={(e) => {
                    setSenha(e.target.value)
                    limparErro('senha')
                  }}
                  className={cx(estiloEntrada(!!erroCampo('senha')), 'pr-11')}
                  placeholder="••••••••"
                />
                <button
                  type="button"
                  onClick={() => setVerSenha((v) => !v)}
                  aria-label={verSenha ? 'Ocultar senha' : 'Mostrar senha'}
                  className="absolute inset-y-0 right-0 flex w-11 items-center justify-center text-slate-400 hover:text-slate-600"
                >
                  {verSenha ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
                </button>
              </div>
            </Campo>

            {erroGeral && (
              <div
                role="alert"
                className="animate-entrar rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-3 text-sm text-rose-700 dark:border-rose-500/30 dark:bg-rose-500/10 dark:text-rose-300"
              >
                {erroGeral}
              </div>
            )}

            <Botao type="submit" carregando={enviando} className="w-full py-3">
              {aba === 'entrar' ? (
                <>
                  <KeyRound className="size-4" /> Entrar
                </>
              ) : (
                <>
                  <UserPlus className="size-4" /> Criar conta e entrar
                </>
              )}
            </Botao>
          </form>

        </div>
      </section>
    </div>
  )
}
