import { Injectable, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { CatalogoApi } from './api';
import { Acto, Catalogo, TipoActo } from './modelos';

/** Catálogos del backend como señales. */
@Injectable({ providedIn: 'root' })
export class CatalogoService {
  readonly catalogo = toSignal<Catalogo | null>(inject(CatalogoApi).catalogo$, { initialValue: null });

  readonly actos = computed(() => this.catalogo()?.actos ?? []);
  readonly porActo = computed(() => new Map<TipoActo, Acto>(this.actos().map(a => [a.codigo, a])));
  readonly secciones = computed(() => this.catalogo()?.secciones ?? []);
  readonly subtipos = computed(() => this.catalogo()?.subtiposIncidencia ?? []);

  etiquetaSeccion(codigo: string | null): string {
    return this.secciones().find(s => s.codigo === codigo)?.etiqueta ?? '';
  }
}
