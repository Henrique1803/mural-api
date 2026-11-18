import { AuthProvider, useAuth } from './auth/AuthContext'
import { Layout } from './components/Layout'
import { ToastProvider } from './components/Toasts'
import { navegar, useRota } from './lib/rota'
import { Acesso } from './pages/Acesso'
import { Mural } from './pages/Mural'
import { Usuarios } from './pages/Usuarios'

function Rotas() {
  const { sessao, isAdmin } = useAuth()
  const rota = useRota()

  if (!sessao) return <Acesso />

  const detalhe = rota.match(/^\/recados\/(\d+)$/)
  let pagina
  if (rota === '/usuarios' && isAdmin) pagina = <Usuarios />
  else if (detalhe) pagina = <Mural idDetalhe={Number(detalhe[1])} />
  else {
    if (rota !== '/mural') queueMicrotask(() => navegar('/mural'))
    pagina = <Mural />
  }

  return <Layout rota={rota}>{pagina}</Layout>
}

export default function App() {
  return (
    <ToastProvider>
      <AuthProvider>
        <Rotas />
      </AuthProvider>
    </ToastProvider>
  )
}
