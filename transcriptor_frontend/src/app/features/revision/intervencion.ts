import { Component, computed, inject, input } from '@angular/core';
import { CatalogoService } from '../../core/catalogo';
import { Intervencion, IntervencionRequest, Lado, MotivoCorreccion, Palabra, Seccion, TipoActo } from '../../core/modelos';
import { limpiarLiteral, tc } from '../../shared/formato';
import { leerRol, valorRol } from '../../shared/roles';
import { Reproductor } from './reproductor';
import { RevisionStore } from './revision-store';

const ORIGEN = { IA: 'Redactado por IA', MANUAL: 'Editado a mano', FORMULA: 'Fórmula' } as const;
const TURNOS: { codigo: TipoActo; etiqueta: string }[] = [
  { codigo: 'ARGUMENTO', etiqueta: 'Para argumentar' },
  { codigo: 'REPLICA', etiqueta: 'Para la réplica' },
  { codigo: 'DUPLICA', etiqueta: 'Para la dúplica' },
];

/** Una fila de la revisión: quién habla, qué acto es, lo que se dijo y lo que va al acta. */
const MOTIVOS: Record<MotivoCorreccion, string> = {
  GLOSARIO: 'Glosario',
  NOMBRE: 'Nombre de la audiencia',
  EXPEDIENTE: 'Número de expediente',
  SEDE: 'Ciudad de la sede',
};

@Component({
  selector: 'app-intervencion',
  templateUrl: './intervencion.html',
  host: {
    class: 'it',
    '[id]': '"i-" + i().id',
    '[class.fuera]': '!i().enActa',
    '[class.dud]': 'i().acto === "SIN_CLASIFICAR"',
    '[class.pend]': 'pendiente()',
    '[class.suena]': 'activa()',
    '[class.foco]': 'store.foco() === i().id',
  },
})
export class IntervencionItem {
  readonly i = input.required<Intervencion>();

  protected readonly store = inject(RevisionStore);
  protected readonly rep = inject(Reproductor);
  protected readonly catalogo = inject(CatalogoService);
  protected readonly turnos = TURNOS;
  protected readonly tc = tc;

  protected readonly meta = computed(() => this.catalogo.porActo().get(this.i().acto));
  protected readonly bloqueada = computed(() => this.store.validada());
  protected readonly redactable = computed(() => ['RESUMEN', 'INFORME'].includes(this.i().tipoRedaccion));
  protected readonly pendiente = computed(() => this.i().enActa && !this.i().textoFinal.trim());
  protected readonly activa = computed(() => this.store.intervencionActual() === this.i().id);
  protected readonly palabraActiva = computed(() => (this.activa() && this.rep.sonando() ? this.store.palabraActual() : -1));
  protected readonly dividiendo = computed(() => this.store.division() === this.i().id);
  protected readonly valorQuien = computed(() => (this.i().rolCorregido ? valorRol(this.i().rol, this.i().indiceJuez) : ''));
  protected readonly mostrarSeccion = computed(() => this.i().enActa && (!this.meta()?.seccionPorDefecto || this.i().acto === 'RESOLUCION'));
  protected readonly mostrarTurno = computed(() => this.i().acto === 'CONCEDER_PALABRA' || this.i().acto === 'TRASLADO');
  protected readonly actos = computed(() => this.catalogo.actos().filter(a => a.codigo !== 'SIN_CLASIFICAR' || a.codigo === this.i().acto));
  protected readonly origen = computed(() => {
    const i = this.i();
    if (i.textoActa == null) return i.textoFormula ? ORIGEN.FORMULA : '';
    return i.origenTexto ? ORIGEN[i.origenTexto] : '';
  });

  protected cambiar(cambios: Partial<IntervencionRequest>): void {
    void this.store.guardar(this.i().id, cambios);
  }

  protected quien(valor: string): void {
    const { rol, indiceJuez } = leerRol(valor);
    this.cambiar({ rolCorregido: rol, indiceJuezCorregido: indiceJuez });
  }

  protected acto(v: string): void {
    this.cambiar({ acto: v as TipoActo });
  }

  protected seccion(v: string): void {
    this.cambiar({ seccion: v as Seccion });
  }

  protected destino(v: string): void {
    this.cambiar({ destino: (v || null) as Lado | null });
  }

  protected turno(v: string): void {
    this.cambiar({ turno: (v || null) as TipoActo | null });
  }

  protected subtipo(v: string): void {
    this.cambiar({ subtipoIncidencia: v || null });
  }

  /** Al salir del texto: si cambió, queda como texto de Relatoría. Vacío: vuelve a la fórmula. */
  protected texto(v: string): void {
    const nuevo = v.trim();
    if (nuevo === this.i().textoFinal.trim()) return;
    this.cambiar({ textoActa: nuevo || null });
  }

  protected partirDelLiteral(): void {
    const literal = this.i().textoLiteral ?? this.i().palabras?.map(p => p.texto).join(' ') ?? '';
    this.cambiar({ textoActa: limpiarLiteral(literal) || null });
  }

  protected clicPalabra(k: number): void {
    const i = this.i();
    if (this.dividiendo()) {
      if (k > 0) void this.store.dividir(i, k);
      return;
    }
    const p = i.palabras?.[k];
    if (p) this.rep.ir(p.inicio, true);
  }

  /** Cambios del corrector en esta intervención: qué se oyó, cómo quedó y por qué. */
  protected readonly correcciones = computed(() => {
    const grupos = new Map<number, { grupo: number; motivo: string; antes: string; ahora: string[]; deshacible: boolean }>();
    for (const w of this.i().palabras ?? []) {
      const c = w.correccion;
      if (!c) continue;
      let g = grupos.get(c.grupo);
      if (!g) {
        g = { grupo: c.grupo, motivo: MOTIVOS[c.motivo], antes: (c.antes ?? []).map(p => p.texto).join(' '), ahora: [], deshacible: !!c.antes };
        grupos.set(c.grupo, g);
      }
      g.ahora.push(w.texto);
    }
    return [...grupos.values()].map(g => ({ ...g, ahora: g.ahora.join(' ') }));
  });

  protected tituloPalabra(w: Palabra): string | null {
    if (!w.correccion) return null;
    const antes = this.correcciones().find(c => c.grupo === w.correccion!.grupo)?.antes;
    return `Corregido (${MOTIVOS[w.correccion.motivo].toLowerCase()})${antes ? `: se transcribió «${antes}»` : ''}`;
  }

  protected deshacer(grupo: number): void {
    void this.store.deshacerCorreccion(this.i(), grupo);
  }

  protected readonly unible = computed(() => !this.bloqueada() && !this.store.literalEliminado() && !!this.store.anterior(this.i()));

  protected unir(): void {
    const i = this.i();
    const previa = this.store.anterior(i);
    if (!previa) return;
    const avisos: string[] = [];
    if (previa.hablante !== i.hablante) avisos.push('Hablan personas distintas: en la fila unida quedará una sola.');
    if (previa.origenTexto === 'IA' || i.origenTexto === 'IA') avisos.push('Lo que redactó la IA se descarta: habrá que pedirlo de nuevo.');
    if (avisos.length && !confirm(`${avisos.join('\n')}\n\n¿Unir con la intervención de ${tc(previa.inicioSeg)}?`)) return;
    void this.store.unirConAnterior(i);
  }

  protected alternarDivision(): void {
    this.store.division.set(this.dividiendo() ? null : this.i().id);
  }
}
