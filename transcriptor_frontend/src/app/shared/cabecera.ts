import { Component, computed, input } from '@angular/core';
import { AudienciaDetalle } from '../core/modelos';
import { EstadoChip } from './estado';

/** Número de expediente, partes, materia y estado. Los botones van como contenido. */
@Component({
  selector: 'app-cabecera',
  imports: [EstadoChip],
  template: `
    <div class="cab">
      <div>
        <b class="mono">{{ d().expediente.numero }}</b>
        <span>{{ partes() }} · {{ d().expediente.materia || 'sin materia' }}</span>
      </div>
      <div class="der">
        <app-estado [estado]="d().estado" [etiqueta]="d().estadoEtiqueta" />
        <ng-content />
      </div>
    </div>
  `,
})
export class Cabecera {
  readonly d = input.required<AudienciaDetalle>();
  protected readonly partes = computed(() => {
    const p = this.d().expediente.partes;
    const n = (lado: string) => p.filter(x => x.lado === lado).map(x => x.nombre).join(' / ') || '—';
    return `${n('DEMANDANTE')} contra ${n('DEMANDADO')}`;
  });
}
