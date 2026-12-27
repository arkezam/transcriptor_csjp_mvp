import { HttpResponse } from '@angular/common/http';

/** Guarda en el equipo el archivo que devolvió el servidor, con el nombre que indica. */
export function guardarArchivo(r: HttpResponse<Blob>, nombrePorDefecto: string): void {
  if (!r.body) return;
  const url = URL.createObjectURL(r.body);
  const a = document.createElement('a');
  a.href = url;
  a.download = nombreDe(r.headers.get('Content-Disposition')) ?? nombrePorDefecto;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 2000);
}

/** filename*=UTF-8''… (con tildes) o filename="…". */
function nombreDe(cabecera: string | null): string | null {
  if (!cabecera) return null;
  const utf8 = /filename\*=UTF-8''([^;]+)/i.exec(cabecera);
  if (utf8) {
    try {
      return decodeURIComponent(utf8[1]);
    } catch {
      // nombre mal codificado: se usa el otro
    }
  }
  const simple = /filename="?([^";]+)"?/i.exec(cabecera);
  return simple ? simple[1] : null;
}
