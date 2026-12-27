/** Utilidades de formato. Fechas: cadenas ISO locales tal como las envía el backend. */

/** Minuto y segundo: 07:45 o 1:02:10. */
export function tc(segundos: number | null | undefined): string {
  const s = Math.max(0, Math.floor(segundos ?? 0));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const ss = String(s % 60).padStart(2, '0');
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${ss}` : `${String(m).padStart(2, '0')}:${ss}`;
}

/** Tiempo para el acta: 00:07:45. */
export function tcActa(segundos: number): string {
  const s = Math.max(0, Math.floor(segundos));
  return [Math.floor(s / 3600), Math.floor((s % 3600) / 60), s % 60].map(x => String(x).padStart(2, '0')).join(':');
}

/** «2025-11-25T09:00:00» → «25/11/2025». */
export function fechaCorta(iso: string | null | undefined): string {
  if (!iso) return '—';
  const [a, m, d] = iso.slice(0, 10).split('-');
  return `${d}/${m}/${a}`;
}

/** «2025-11-25T09:00:00» → «09:00». */
export function hora(iso: string | null | undefined): string {
  return iso && iso.length >= 16 ? iso.slice(11, 16) : '';
}

/** «09:05:00» → «09:05». */
export function hhmm(t: string | null | undefined): string {
  return t ? t.slice(0, 5) : '';
}

export function tamano(bytes: number): string {
  if (bytes >= 1024 ** 3) return (bytes / 1024 ** 3).toFixed(2).replace('.', ',') + ' GB';
  if (bytes >= 1024 ** 2) return (bytes / 1024 ** 2).toFixed(1).replace('.', ',') + ' MB';
  return Math.ceil(bytes / 1024) + ' KB';
}

/** Sin tildes, en minúsculas y con espacios simples. */
export function norm(s: string | null | undefined): string {
  return (s ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/\s+/g, ' ').trim();
}

const MULETILLAS = /^(eh+|ehm+|em+|mmm+|este|o sea|digamos|bueno|ya)[,.]*$/i;

/** Punto de partida para redactar a mano: el literal sin muletillas ni palabras repetidas. */
export function limpiarLiteral(s: string): string {
  const salida: string[] = [];
  for (const w of s.split(/\s+/).filter(Boolean)) {
    if ((MULETILLAS.test(w) && !/^este$/i.test(w)) || /^este,/i.test(w)) continue;
    const limpia = (x: string) => norm(x).replace(/[^\w]/g, '');
    if (salida.length && limpia(w) && limpia(salida[salida.length - 1]) === limpia(w)) {
      salida[salida.length - 1] = w;
      continue;
    }
    salida.push(w);
  }
  const t = salida.join(' ').replace(/\s+([,.;:?!])/g, '$1').replace(/^[,.\s]+/, '');
  return t.charAt(0).toUpperCase() + t.slice(1);
}
