import { Component, DestroyRef, ElementRef, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AudienciaActual } from '../../core/audiencia-actual';
import { AvisoService } from '../../core/aviso';
import { CatalogoService } from '../../core/catalogo';
import { Alerta, Intervencion, Voz } from '../../core/modelos';
import { AlertasLista } from '../../shared/alertas';
import { Cabecera } from '../../shared/cabecera';
import { norm, tc } from '../../shared/formato';
import { valorRol } from '../../shared/roles';
import { IntervencionItem } from './intervencion';
import { Reproductor } from './reproductor';
import { RevisionStore } from './revision-store';

type Filtro = 'todas' | 'acta' | 'fuera' | 'pend';

interface Fila {
  clave: string;
  titulo?: string;
  i?: Intervencion;
}

@Component({
  selector: 'app-revision',
  imports: [RouterLink, Cabecera, AlertasLista, IntervencionItem],
  providers: [Reproductor, RevisionStore],
  templateUrl: './revision.html',
  host: { '(document:keydown)': 'tecla($event)' },
})
export class RevisionPagina {
  readonly id = input.required<string>();
  /** ?foco=<id>: llegar directo a una intervención (desde el acta). */
  readonly foco = input<string>();

  protected readonly store = inject(RevisionStore);
  protected readonly rep = inject(Reproductor);
  protected readonly actual = inject(AudienciaActual);
  private readonly catalogo = inject(CatalogoService);
  private readonly aviso = inject(AvisoService);
  private readonly router = inject(Router);

  protected readonly busqueda = signal('');
  protected readonly filtro = signal<Filtro>('todas');
  protected readonly cargando = signal(true);
  private readonly elegidas = signal<Record<number, string>>({});
  private readonly dlgGlosario = viewChild.required<ElementRef<HTMLDialogElement>>('dlgGlosario');
  protected readonly glVariante = signal('');
  protected readonly glCorrecto = signal('');
  protected readonly glGuardando = signal(false);
  private seleccion = '';

  protected readonly filtros: { clave: Filtro; titulo: string }[] = [
    { clave: 'todas', titulo: 'Todas' },
    { clave: 'acta', titulo: 'En el acta' },
    { clave: 'fuera', titulo: 'Omitidas' },
    { clave: 'pend', titulo: 'Pendientes' },
  ];
  protected readonly velocidades = [0.75, 1, 1.25, 1.5, 2];
  protected readonly tc = tc;

  protected readonly filas = computed<Fila[]>(() => {
    const q = norm(this.busqueda());
    const f = this.filtro();
    const porActo = this.catalogo.porActo();
    const pendiente = (i: Intervencion) => i.acto === 'SIN_CLASIFICAR'
      || (i.enActa && !i.textoFinal.trim())
      || (!!porActo.get(i.acto)?.requiereConfirmacion && !i.confirmada);
    const pasa = (i: Intervencion) =>
      (f === 'todas' || (f === 'acta' && i.enActa) || (f === 'fuera' && !i.enActa) || (f === 'pend' && pendiente(i)))
      && (!q || norm(`${i.textoLiteral ?? ''} ${i.textoFinal}`).includes(q));
    const res: Fila[] = [];
    let seccion: string | null = null;
    for (const i of this.store.intervenciones()) {
      if (!pasa(i)) continue;
      if (i.enActa && f !== 'fuera' && i.seccion !== seccion) {
        seccion = i.seccion;
        res.push({ clave: 's' + i.id, titulo: this.catalogo.etiquetaSeccion(seccion) });
      }
      res.push({ clave: 'i' + i.id, i });
    }
    return res;
  });

  protected readonly secciones = computed(() => this.catalogo.secciones().map(s => {
    const lista = this.store.intervenciones().filter(i => i.enActa && i.seccion === s.codigo);
    return { codigo: s.codigo, etiqueta: s.etiqueta, cuenta: lista.length, primera: lista[0]?.id ?? null };
  }));

  protected readonly porRedactar = computed(() => this.store.intervenciones()
    .filter(i => (i.tipoRedaccion === 'RESUMEN' || i.tipoRedaccion === 'INFORME') && i.origenTexto !== 'MANUAL' && !i.textoFinal.trim())
    .length);

  private readonly duracion = computed(() => this.rep.duracion() || this.store.datos()?.duracionSeg || 1);

  protected readonly segmentos = computed(() => {
    const l = this.store.intervenciones();
    const d = this.duracion();
    return l.map((i, k) => ({
      left: (i.inicioSeg / d) * 100,
      width: Math.max(0.15, (((l[k + 1]?.inicioSeg ?? d) - i.inicioSeg) / d) * 100 - 0.1),
      fuera: !i.enActa,
    }));
  });
  protected readonly segundo = computed(() => Math.floor(this.rep.t()));
  protected readonly cabezal = computed(() => Math.min(100, (this.rep.t() / this.duracion()) * 100));

  protected readonly estadoIa = computed(() => {
    const t = this.actual.detalle()?.trabajo;
    if (!t || !this.store.iaEnCurso()) return '';
    return t.estado === 'EN_COLA' ? 'IA: en cola' : `IA: procesando${t.avance ? ' ' + t.avance + ' %' : '…'}`;
  });

  constructor() {
    effect(() => {
      const id = Number(this.id());
      untracked(() => void this.cargar(id));
    });

    // Mientras suena, la lista acompaña al audio
    effect(() => {
      const id = this.store.intervencionActual();
      if (id == null || !this.rep.sonando() || !this.rep.seguir()) return;
      untracked(() => document.getElementById('i-' + id)?.scrollIntoView({ block: 'nearest' }));
    });

    // Mientras el PC procesa un trabajo de IA, se consulta su avance
    const t = setInterval(() => void this.vigilarIa(), 5000);
    inject(DestroyRef).onDestroy(() => clearInterval(t));
  }

  // ---------- voces

  protected valorVoz(v: Voz): string {
    return this.elegidas()[v.id] ?? valorRol(v.rol, v.indiceJuez);
  }

  protected cambiada(v: Voz): boolean {
    const e = this.elegidas()[v.id];
    return e != null && e !== valorRol(v.rol, v.indiceJuez);
  }

  protected elegirVoz(v: Voz, valor: string): void {
    this.elegidas.update(x => ({ ...x, [v.id]: valor }));
  }

  protected async confirmarVoz(v: Voz): Promise<void> {
    await this.store.fijarVoz(v, this.valorVoz(v), true);
    this.elegidas.update(x => {
      const { [v.id]: _, ...resto } = x;
      return resto;
    });
  }

  protected escuchar(v: Voz): void {
    const desde = v.muestraInicioSeg ?? 0;
    this.rep.ir(desde, true, desde + 10);
  }

  // ---------- navegación

  protected enfocar(id: number): void {
    if (!this.filas().some(f => f.i?.id === id)) {
      this.filtro.set('todas');
      this.busqueda.set('');
    }
    setTimeout(() => {
      document.getElementById('i-' + id)?.scrollIntoView({ block: 'center' });
      this.store.foco.set(id);
      setTimeout(() => this.store.foco.update(f => (f === id ? null : f)), 1800);
    });
  }

  protected irAlerta(a: Alerta): void {
    const id = this.store.id();
    switch (a.destino.vista) {
      case 'EXPEDIENTE':
        void this.router.navigate(['/audiencias', id, 'expediente']);
        return;
      case 'ACTA':
        void this.router.navigate(['/audiencias', id, 'acta']);
        return;
      default:
        if (a.destino.intervencionId) this.enfocar(a.destino.intervencionId);
        else if (a.destino.vozId) {
          const vozId = a.destino.vozId;
          document.getElementById('voz-' + vozId)?.scrollIntoView({ block: 'center' });
          this.store.focoVoz.set(vozId);
          setTimeout(() => this.store.focoVoz.set(null), 1800);
        }
    }
  }

  /** Antes del clic: lo seleccionado en «Lo que se dijo» se pierde al pulsar el botón en algunos navegadores. */
  protected capturarSeleccion(): void {
    this.seleccion = window.getSelection()?.toString().replace(/\s+/g, ' ').trim().slice(0, 200) ?? '';
  }

  protected abrirGlosario(): void {
    this.glVariante.set(this.seleccion);
    this.glCorrecto.set('');
    this.dlgGlosario().nativeElement.showModal();
  }

  protected async guardarGlosario(): Promise<void> {
    const correcto = this.glCorrecto().trim();
    if (!correcto || this.glGuardando()) return;
    this.glGuardando.set(true);
    const ok = await this.store.agregarAlGlosario(correcto, this.glVariante().trim());
    this.glGuardando.set(false);
    if (ok) this.dlgGlosario().nativeElement.close();
  }

  protected async volverAClasificar(): Promise<void> {
    if (confirm('Se volverán a clasificar por reglas las intervenciones que no clasificaste a mano. Lo que propuso la IA en ellas se reemplaza. ¿Continuar?')) {
      await this.store.clasificarPorReglas();
    }
  }

  protected saltar(e: MouseEvent): void {
    const caja = (e.currentTarget as HTMLElement).getBoundingClientRect();
    this.rep.ir(((e.clientX - caja.left) / caja.width) * this.duracion());
  }

  /** Espacio: reproducir o pausar, salvo al escribir o al usar un control. */
  protected tecla(e: KeyboardEvent): void {
    const objetivo = e.target as HTMLElement;
    if (e.code !== 'Space' || objetivo.closest('input, textarea, select, button, [contenteditable]')) return;
    e.preventDefault();
    this.rep.alternar();
  }

  // ---------- privados

  private async cargar(id: number): Promise<void> {
    this.cargando.set(true);
    try {
      await this.store.cargar(id);
      const foco = Number(this.foco());
      if (foco) this.enfocar(foco);
    } catch {
      // El aviso muestra el motivo
    } finally {
      this.cargando.set(false);
    }
  }

  private async vigilarIa(): Promise<void> {
    if (!this.store.iaEnCurso()) return;
    try {
      const d = await this.actual.cargar(this.store.id());
      if (this.store.iaEnCurso()) return;
      await this.store.recargar();
      if (d.trabajo?.estado === 'FALLIDO') this.aviso.error('La IA no pudo terminar: ' + (d.trabajo.error ?? 'sin detalle'));
      else this.aviso.ok('La IA terminó. Revisa lo que propuso.');
    } catch {
      // Se reintenta en la siguiente vuelta
    }
  }
}
