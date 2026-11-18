const relativo = new Intl.RelativeTimeFormat('pt-BR', { numeric: 'auto' })
const completo = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'long', timeStyle: 'medium' })

export function tempoRelativo(iso: string, agora = Date.now()): string {
  const segundos = Math.round((new Date(iso).getTime() - agora) / 1000)
  const abs = Math.abs(segundos)
  if (abs < 45) return 'agora mesmo'
  if (abs < 3600) return relativo.format(Math.round(segundos / 60), 'minute')
  if (abs < 86400) return relativo.format(Math.round(segundos / 3600), 'hour')
  if (abs < 86400 * 30) return relativo.format(Math.round(segundos / 86400), 'day')
  return completo.format(new Date(iso))
}

export function dataCompleta(iso: string): string {
  return completo.format(new Date(iso))
}

/** Matiz estável por nome de usuário, para avatar e destaque do cartão. */
export function matiz(texto: string): number {
  let h = 0
  for (const c of texto) h = (h * 31 + c.charCodeAt(0)) >>> 0
  return h % 360
}

export function cx(...classes: (string | false | null | undefined)[]): string {
  return classes.filter(Boolean).join(' ')
}
