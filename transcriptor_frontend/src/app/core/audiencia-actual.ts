import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AudienciaApi } from './api';
import { AudienciaDetalle, EstadoAudiencia } from './modelos';

const EN_PROCESO: EstadoAudiencia[] = ['PREPARANDO_AUDIO', 'EN_COLA', 'TRANSCRIBIENDO', 'ANALIZANDO'];
const CON_TRANSCRIPCION: EstadoAudiencia[] = ['POR_IDENTIFICAR', 'ANALIZANDO', 'POR_REVISAR', 'VALIDADA'];

/** La audiencia abierta: la comparten la barra de pasos y las pantallas de una audiencia. */
@Injectable({ providedIn: 'root' })
export class AudienciaActual {
  private readonly api = inject(AudienciaApi);

  readonly detalle = signal<AudienciaDetalle | null>(null);
  readonly id = computed(() => this.detalle()?.id ?? null);
  readonly validada = computed(() => this.detalle()?.estado === 'VALIDADA');
  /** Hay voces e intervenciones que revisar (aunque se esté procesando otra cosa). */
  readonly conTranscripcion = computed(() => {
    const d = this.detalle();
    return !!d && (CON_TRANSCRIPCION.includes(d.estado) || d.duracionTranscripcionSeg != null);
  });
  /** El servidor o el PC con GPU están trabajando: conviene volver a consultar. */
  readonly procesando = computed(() => {
    const d = this.detalle();
    if (!d) return false;
    return EN_PROCESO.includes(d.estado)
      || d.grabacion?.estado === 'RECIBIDA' || d.grabacion?.estado === 'PROCESANDO'
      || d.trabajo?.estado === 'EN_COLA' || d.trabajo?.estado === 'EN_PROCESO';
  });

  async cargar(id: number): Promise<AudienciaDetalle> {
    const d = await firstValueFrom(this.api.obtener(id));
    this.detalle.set(d);
    return d;
  }

  fijar(d: AudienciaDetalle): void {
    this.detalle.set(d);
  }

  limpiar(): void {
    this.detalle.set(null);
  }
}
