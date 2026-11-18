import { useSyncExternalStore } from 'react'

/** Roteamento mínimo por hash (#/mural, #/recados/12...), sem dependência extra. */
function inscrever(ouvinte: () => void) {
  window.addEventListener('hashchange', ouvinte)
  return () => window.removeEventListener('hashchange', ouvinte)
}

export function useRota(): string {
  const hash = useSyncExternalStore(inscrever, () => window.location.hash)
  return hash.replace(/^#/, '') || '/'
}

export function navegar(caminho: string) {
  window.location.hash = caminho
}
