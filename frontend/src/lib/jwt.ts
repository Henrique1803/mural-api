/** Lê as claims do token para a interface (perfil e expiração). A validação acontece no backend. */

export type ClaimsJwt = {
  sub?: string
  exp?: number
  scope?: string
  [claim: string]: unknown
}

function base64UrlParaTexto(parte: string): string {
  const base64 = parte.replace(/-/g, '+').replace(/_/g, '/')
  const preenchido = base64 + '='.repeat((4 - (base64.length % 4)) % 4)
  const bytes = Uint8Array.from(atob(preenchido), (c) => c.charCodeAt(0))
  return new TextDecoder().decode(bytes)
}

export function lerClaims(token: string): ClaimsJwt {
  try {
    return JSON.parse(base64UrlParaTexto(token.split('.')[1] ?? ''))
  } catch {
    return {}
  }
}
