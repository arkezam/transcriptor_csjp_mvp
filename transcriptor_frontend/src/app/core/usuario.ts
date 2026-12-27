import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

const CLAVE = 'sira.usuario';

/**
 * Nombre de quien usa el portal, para la auditoría del backend (encabezado X-Usuario).
 * Provisional: cuando entre Spring Security, el usuario saldrá de la sesión.
 */
@Injectable({ providedIn: 'root' })
export class UsuarioService {
  readonly nombre = signal(localStorage.getItem(CLAVE) ?? '');

  fijar(nombre: string): void {
    const limpio = nombre.trim().slice(0, 100);
    this.nombre.set(limpio);
    if (limpio) localStorage.setItem(CLAVE, limpio);
    else localStorage.removeItem(CLAVE);
  }
}

export const usuarioInterceptor: HttpInterceptorFn = (req, next) => {
  const nombre = inject(UsuarioService).nombre();
  return next(nombre && req.url.startsWith('/api/') ? req.clone({ setHeaders: { 'X-Usuario': nombre } }) : req);
};
