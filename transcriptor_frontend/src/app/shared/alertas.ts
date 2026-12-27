import { Component, computed, input, output } from '@angular/core';
import { Alerta } from '../core/modelos';

/** Controles del acta. BLOQUEA impide validar; REVISAR se puede marcar como revisada. */
@Component({
  selector: 'app-alertas',
  template: `
    <h2>Controles <span class="cnt">{{ abiertas() }}</span></h2>
    @if (validada()) {
      <p class="ayuda">Acta validada. No hay pendientes.</p>
    } @else {
      @if (abiertas() === 0) {
        <p class="listo">Todo resuelto. El acta se puede validar.</p>
      }
      <ul class="alertas">
        @for (a of alertas(); track a.clave) {
          <li [class]="a.nivel" [class.rev]="a.revisada">
            <button class="irse" type="button" (click)="ir.emit(a)">
              <b>{{ a.titulo }}</b><span>{{ a.detalle }}</span>
            </button>
            @if (a.nivel === 'REVISAR') {
              <button class="b lig" type="button" (click)="revisada.emit(a)">{{ a.revisada ? 'Reabrir' : 'Revisado' }}</button>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class AlertasLista {
  readonly alertas = input.required<Alerta[]>();
  readonly validada = input(false);
  readonly ir = output<Alerta>();
  readonly revisada = output<Alerta>();
  protected readonly abiertas = computed(() => this.alertas().filter(a => !a.revisada).length);
}
