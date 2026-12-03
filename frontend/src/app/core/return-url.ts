/** Solo rutas internas: evita redirigir a otro sitio con `?returnUrl=`. */
export function safeReturnUrl(url: string | null | undefined): string | null {
  return url && /^\/(?![/\\])/.test(url) && !url.startsWith('/login') ? url : null;
}
