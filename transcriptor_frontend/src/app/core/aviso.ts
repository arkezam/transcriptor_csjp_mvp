import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { Problema } from './modelos';

export interface MensajeAviso {
  texto: string;
  mal: boolean;
}

/** Mensaje breve al pie de la pantalla. */
@Injectable({ providedIn: 'root' })
export class AvisoService {
  readonly actual = signal<MensajeAviso | null>(null);
  private temporizador?: ReturnType<typeof setTimeout>;

  ok(texto: string): void {
    this.mostrar(texto, false);
  }

  error(texto: string): void {
    this.mostrar(texto, true);
  }

  private mostrar(texto: string, mal: boolean): void {
    clearTimeout(this.temporizador);
    this.actual.set({ texto, mal });
    this.temporizador = setTimeout(() => this.actual.set(null), mal ? 7000 : 3500);
  }
}

/** Texto legible de un error del backend (Problem Details) o de la red. */
export function mensajeDeError(e: unknown): string {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return 'No hay conexión con el servidor.';
    const p = e.error as Problema | null;
    if (p && typeof p === 'object' && (p.detail || p.title)) return p.detail || p.title || '';
    return `Error ${e.status} del servidor.`;
  }
  return e instanceof Error ? e.message : 'Ocurrió un error inesperado.';
}

/** Todo error HTTP se muestra en el aviso; quien llamó igual recibe el error. */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const aviso = inject(AvisoService);
  return next(req).pipe(
    catchError((e: unknown) => {
      // En una descarga el error llega como Blob: se lee para mostrar el motivo
      if (e instanceof HttpErrorResponse && e.error instanceof Blob) {
        return from(e.error.text()).pipe(switchMap(texto => {
          const leido = new HttpErrorResponse({
            error: leerJson(texto), headers: e.headers, status: e.status, statusText: e.statusText, url: e.url ?? undefined,
          });
          aviso.error(mensajeDeError(leido));
          return throwError(() => leido);
        }));
      }
      aviso.error(mensajeDeError(e));
      return throwError(() => e);
    }),
  );
};

function leerJson(texto: string): unknown {
  try {
    return JSON.parse(texto);
  } catch {
    return null;
  }
}
