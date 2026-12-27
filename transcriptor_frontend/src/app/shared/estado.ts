import { Component, computed, input } from '@angular/core';
import { EstadoAudiencia } from '../core/modelos';

const CLASE: Record<EstadoAudiencia, string> = {
  PROGRAMADA: 'gris',
  PREPARANDO_AUDIO: 'azul',
  EN_COLA: 'azul',
  TRANSCRIBIENDO: 'azul',
  POR_IDENTIFICAR: 'ambar',
  ANALIZANDO: 'azul',
  POR_REVISAR: 'ambar',
  VALIDADA: 'verde',
  ERROR: 'rojo',
};

@Component({
  selector: 'app-estado',
  template: `<span class="est" [class]="'est ' + clase()">{{ etiqueta() }}</span>`,
})
export class EstadoChip {
  readonly estado = input.required<EstadoAudiencia>();
  readonly etiqueta = input.required<string>();
  protected readonly clase = computed(() => CLASE[this.estado()]);
}
