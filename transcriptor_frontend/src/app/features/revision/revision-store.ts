import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AudienciaApi, GlosarioApi, RevisionApi } from '../../core/api';
import { AudienciaActual } from '../../core/audiencia-actual';
import { AvisoService } from '../../core/aviso';
import { Alerta, Intervencion, IntervencionRequest, Transcripcion, Voz } from '../../core/modelos';
import { norm } from '../../shared/formato';
import { leerRol, opcionesRol } from '../../shared/roles';
import { Reproductor } from './reproductor';

/** Estado de la pantalla «Revisión»: transcripción, alertas y acciones contra el backend. */
@Injectable()
export class RevisionStore {
  private readonly api = inject(RevisionApi);
  private readonly audienciaApi = inject(AudienciaApi);
  private readonly actual = inject(AudienciaActual);
  private readonly aviso = inject(AvisoService);
  private readonly glosario = inject(GlosarioApi);
  readonly rep = inject(Reproductor);

  readonly id = signal(0);
  readonly datos = signal<Transcripcion | null>(null);
  readonly intervenciones = signal<Intervencion[]>([]);
  readonly alertas = signal<Alerta[]>([]);
  /** Intervención que se está dividiendo: el siguiente clic en una palabra la corta. */
  readonly division = signal<number | null>(null);
  readonly foco = signal<number | null>(null);
  readonly focoVoz = signal<number | null>(null);
  readonly ocupado = signal(false);

  readonly detalle = this.actual.detalle;
  readonly voces = computed(() => this.datos()?.voces ?? []);
  readonly validada = computed(() => this.datos()?.estado === 'VALIDADA');
  /** Se validó y se borró el literal: queda solo el texto del acta, sin IA ni reclasificación. */
  readonly literalEliminado = computed(() => this.datos()?.literalEliminado ?? false);
  readonly opciones = computed(() => {
    const d = this.detalle();
    return d ? opcionesRol(d) : [];
  });
  /** Hay un trabajo de IA en cola o en proceso para esta audiencia. */
  readonly iaEnCurso = computed(() => {
    const t = this.detalle()?.trabajo ?? this.datos()?.trabajo;
    return !!t && t.tipo !== 'TRANSCRIPCION' && (t.estado === 'EN_COLA' || t.estado === 'EN_PROCESO');
  });

  /** La intervención que suena: la última que empezó antes del cabezal. */
  readonly intervencionActual = computed(() => {
    const l = this.intervenciones();
    if (!l.length) return null;
    const t = this.rep.t() + 0.01;
    let lo = 0;
    let hi = l.length - 1;
    while (lo < hi) {
      const m = (lo + hi + 1) >> 1;
      if (l[m].inicioSeg <= t) lo = m;
      else hi = m - 1;
    }
    return l[lo].id;
  });

  readonly palabraActual = computed(() => {
    const id = this.intervencionActual();
    const p = this.intervenciones().find(i => i.id === id)?.palabras;
    if (!p?.length) return -1;
    const t = this.rep.t();
    let lo = 0;
    let hi = p.length - 1;
    while (lo < hi) {
      const m = (lo + hi + 1) >> 1;
      if (p[m].inicio <= t) lo = m;
      else hi = m - 1;
    }
    return lo;
  });

  private readonly colas = new Map<number, Promise<unknown>>();
  private temporizadorAlertas?: ReturnType<typeof setTimeout>;

  async cargar(id: number): Promise<void> {
    this.id.set(id);
    const [t] = await Promise.all([
      firstValueFrom(this.api.transcripcion(id)),
      this.actual.id() === id ? Promise.resolve(this.actual.detalle()) : this.actual.cargar(id),
    ]);
    this.aplicar(t);
    this.ponerAudio();
  }

  async recargar(): Promise<void> {
    const id = this.id();
    const [t] = await Promise.all([firstValueFrom(this.api.transcripcion(id)), this.actual.cargar(id)]);
    this.aplicar(t);
    this.ponerAudio();
  }

  // ---------- voces

  async fijarVoz(v: Voz, valor: string, confirmada: boolean): Promise<void> {
    const { rol, indiceJuez } = leerRol(valor);
    this.ocupado.set(true);
    try {
      const t = await firstValueFrom(this.api.voz(this.id(), v.id, rol, indiceJuez, confirmada));
      const antes = this.datos()?.clasificadaEn;
      this.aplicar(t);
      void this.actual.cargar(this.id());
      if (!antes && t.clasificadaEn) this.aviso.ok('Voces confirmadas. Las intervenciones se clasificaron por reglas.');
    } catch {
      this.datos.update(d => (d ? { ...d } : d));
    } finally {
      this.ocupado.set(false);
    }
  }

  // ---------- intervenciones

  /** Guarda cambios de una intervención. Las ediciones de una misma fila van en orden, con su versión. */
  guardar(id: number, cambios: Partial<IntervencionRequest>): Promise<void> {
    const previa = this.colas.get(id) ?? Promise.resolve();
    const siguiente = previa.then(async () => {
      const i = this.intervenciones().find(x => x.id === id);
      if (!i) return;
      try {
        const nueva = await firstValueFrom(this.api.intervencion(id, { ...this.request(i), ...cambios }));
        this.reemplazar(nueva);
        // La forma de notificación depende de quién autorizó su casilla: cambia el texto de otras filas
        if (i.acto === 'AUTORIZA_CASILLA' || nueva.acto === 'AUTORIZA_CASILLA' || i.rolCorregido !== nueva.rolCorregido) {
          await this.recargar();
        } else {
          this.recargarAlertas();
        }
      } catch {
        this.reemplazar({ ...i }); // vuelve a mostrar lo guardado
      }
    });
    this.colas.set(id, siguiente.catch(() => undefined));
    return siguiente;
  }

  async dividir(i: Intervencion, indicePalabra: number): Promise<void> {
    this.division.set(null);
    try {
      await firstValueFrom(this.api.dividir(i.id, indicePalabra));
      await this.recargar();
    } catch {
      // El aviso muestra el motivo
    }
  }

  /** La intervención de arriba en la audiencia, aunque el filtro la oculte. */
  anterior(i: Intervencion): Intervencion | null {
    const l = this.intervenciones();
    return l[l.findIndex(x => x.id === i.id) - 1] ?? null;
  }

  async unirConAnterior(i: Intervencion): Promise<void> {
    const previa = this.anterior(i);
    if (!previa) return;
    this.division.set(null);
    this.ocupado.set(true);
    try {
      // Lo que se estaba escribiendo en las dos filas se guarda antes de unirlas
      await Promise.all([this.colas.get(previa.id), this.colas.get(i.id)]);
      const unida = await firstValueFrom(this.api.unirConAnterior(i.id));
      await this.recargar();
      this.foco.set(unida.id);
      this.aviso.ok('Intervenciones unidas. Revisa quién habla, el acto y el texto.');
    } catch {
      // El aviso muestra el motivo
    } finally {
      this.ocupado.set(false);
    }
  }

  // ---------- corrección de la transcripción

  /** Aplica de nuevo los nombres de la audiencia y el glosario. Lo deshecho a mano no cambia. */
  async corregirTranscripcion(avisarSiNada = true): Promise<void> {
    await this.ejecutar(async () => {
      const r = await firstValueFrom(this.api.corregir(this.id()));
      await this.recargar();
      if (r.correcciones) {
        this.aviso.ok(`${r.correcciones} ${r.correcciones === 1 ? 'corrección' : 'correcciones'} en ${r.intervenciones} ${r.intervenciones === 1 ? 'intervención' : 'intervenciones'}.`);
      } else if (avisarSiNada) {
        this.aviso.ok('No había nada nuevo que corregir.');
      }
    });
  }

  async deshacerCorreccion(i: Intervencion, grupo: number): Promise<void> {
    try {
      this.reemplazar(await firstValueFrom(this.api.deshacerCorreccion(i.id, grupo)));
      this.recargarAlertas();
    } catch {
      // El aviso muestra el motivo
    }
  }

  /**
   * Agrega al glosario cómo se transcribe mal un término (o solo el término) y vuelve a corregir la audiencia.
   * Si el término ya está, se le suma la variante.
   */
  async agregarAlGlosario(correcto: string, variante: string): Promise<boolean> {
    try {
      const lista = await firstValueFrom(this.glosario.listar());
      const existente = lista.find(g => norm(g.correcto) === norm(correcto));
      if (existente) {
        const variantes = variante && !existente.variantes.some(v => norm(v) === norm(variante))
          ? [...existente.variantes, variante] : existente.variantes;
        await firstValueFrom(this.glosario.actualizar(existente.id, {
          correcto: existente.correcto, variantes, activo: true, nota: existente.nota, version: existente.version,
        }));
      } else {
        await firstValueFrom(this.glosario.crear({ correcto, variantes: variante ? [variante] : [], activo: true, nota: null }));
      }
    } catch {
      return false;
    }
    await this.corregirTranscripcion(false);
    return true;
  }

  // ---------- alertas

  recargarAlertas(espera = 400): void {
    clearTimeout(this.temporizadorAlertas);
    this.temporizadorAlertas = setTimeout(() => {
      this.api.alertas(this.id()).subscribe({ next: a => this.alertas.set(a), error: () => undefined });
    }, espera);
  }

  async alternarRevisada(a: Alerta): Promise<void> {
    try {
      await firstValueFrom(a.revisada ? this.api.desmarcarRevisada(this.id(), a.clave) : this.api.marcarRevisada(this.id(), a.clave));
      this.recargarAlertas(0);
    } catch {
      // El aviso muestra el motivo
    }
  }

  // ---------- IA y clasificación

  async analizarConIa(): Promise<void> {
    await this.ejecutar(async () => {
      await firstValueFrom(this.api.analisisIa(this.id()));
      this.aviso.ok('Análisis con IA en cola. El PC con GPU lo tomará en orden.');
    });
  }

  async redactarConIa(ids: number[] = []): Promise<void> {
    await this.ejecutar(async () => {
      await firstValueFrom(this.api.redaccionIa(this.id(), ids));
      this.aviso.ok(ids.length === 1 ? 'Redacción en cola.' : 'Redacciones en cola. El PC con GPU las tomará en orden.');
    });
  }

  async clasificarPorReglas(): Promise<void> {
    await this.ejecutar(async () => {
      this.aplicar(await firstValueFrom(this.api.clasificar(this.id())));
      this.aviso.ok('Intervenciones clasificadas de nuevo. Lo que clasificaste a mano no cambió.');
    });
  }

  // ---------- privados

  private async ejecutar(accion: () => Promise<void>): Promise<void> {
    this.ocupado.set(true);
    try {
      await accion();
      await this.actual.cargar(this.id());
    } catch {
      // El aviso muestra el motivo
    } finally {
      this.ocupado.set(false);
    }
  }

  private aplicar(t: Transcripcion): void {
    this.datos.set(t);
    this.intervenciones.set(t.intervenciones);
    this.recargarAlertas(0);
  }

  private reemplazar(nueva: Intervencion): void {
    this.intervenciones.update(l => l.map(x => (x.id === nueva.id ? nueva : x)));
  }

  private ponerAudio(): void {
    const g = this.detalle()?.grabacion;
    const url = g && g.estado === 'ALMACENADA' ? this.audienciaApi.urlAudio(g.uuid) : null;
    this.rep.cargar(url, g?.duracionAudioSeg ?? this.datos()?.duracionSeg ?? null);
  }

  private request(i: Intervencion): IntervencionRequest {
    return {
      version: i.version,
      acto: i.acto,
      seccion: i.seccion,
      destino: i.destino,
      subtipoIncidencia: i.subtipoIncidencia,
      turno: i.turno,
      textoActa: i.textoActa,
      confirmada: i.confirmada,
      rolCorregido: i.rolCorregido ? i.rol : null,
      indiceJuezCorregido: i.rolCorregido ? i.indiceJuez : null,
    };
  }
}
