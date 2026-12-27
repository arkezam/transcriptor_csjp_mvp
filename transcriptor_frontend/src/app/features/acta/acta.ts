import { Component, ElementRef, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ActaApi, AudienciaApi, RevisionApi } from '../../core/api';
import { AudienciaActual } from '../../core/audiencia-actual';
import { AvisoService } from '../../core/aviso';
import { Acta, ActaDocumento, Alerta, FormatoActa, OrigenTexto, Trozo } from '../../core/modelos';
import { AlertasLista } from '../../shared/alertas';
import { Cabecera } from '../../shared/cabecera';
import { guardarArchivo } from '../../shared/descarga';
import { fechaCorta, hhmm, hora } from '../../shared/formato';

const ORIGEN_TEXTO: Record<OrigenTexto, string> = { FORMULA: 'Fórmula', IA: 'IA', MANUAL: 'Editado' };

/**
 * El acta tal como la arma el servidor: la misma que va al Word. Aquí se completan los datos
 * manuales, se guardan versiones, se valida y se descarga en Word o PDF.
 */
@Component({
  selector: 'app-acta',
  imports: [NgTemplateOutlet, RouterLink, Cabecera, AlertasLista],
  templateUrl: './acta.html',
})
export class ActaPagina {
  readonly id = input.required<string>();

  private readonly actaApi = inject(ActaApi);
  private readonly audienciaApi = inject(AudienciaApi);
  private readonly revisionApi = inject(RevisionApi);
  private readonly aviso = inject(AvisoService);
  private readonly router = inject(Router);
  protected readonly actual = inject(AudienciaActual);

  private readonly dlgValidar = viewChild.required<ElementRef<HTMLDialogElement>>('dlgValidar');
  private readonly dlgReabrir = viewChild.required<ElementRef<HTMLDialogElement>>('dlgReabrir');
  private readonly dlgVersion = viewChild.required<ElementRef<HTMLDialogElement>>('dlgVersion');

  protected readonly acta = signal<Acta | null>(null);
  protected readonly alertas = signal<Alerta[]>([]);
  protected readonly cargando = signal(true);
  protected readonly ocupado = signal(false);
  protected readonly verOrigen = signal(false);
  protected readonly contrastada = signal(false);

  protected readonly hhmm = hhmm;
  protected readonly fechaCorta = fechaCorta;
  protected readonly hora = hora;

  protected readonly d = this.actual.detalle;
  protected readonly doc = computed(() => this.acta()?.documento ?? null);
  protected readonly validada = computed(() => this.acta()?.validada ?? false);
  protected readonly abiertas = computed(() => this.alertas().filter(a => !(a.nivel === 'REVISAR' && a.revisada)).length);
  /** Por qué no se puede validar todavía; null si se puede. */
  protected readonly impedimento = computed(() => {
    const a = this.acta();
    if (!a) return 'Cargando…';
    if (a.estado === 'ANALIZANDO') return 'Espera a que termine el análisis con IA.';
    if (a.estado !== 'POR_REVISAR') return 'La revisión de la transcripción no está terminada.';
    const n = this.abiertas();
    return n ? `Faltan ${n} ${n === 1 ? 'control' : 'controles'} por resolver.` : null;
  });

  constructor() {
    effect(() => {
      const id = Number(this.id());
      untracked(() => void this.cargar(id));
    });
  }

  // ---------- descargas y versiones

  protected async descargar(formato: FormatoActa, numero: number | null = null): Promise<void> {
    this.ocupado.set(true);
    try {
      const r = await firstValueFrom(this.actaApi.descargar(Number(this.id()), formato, numero));
      guardarArchivo(r, `acta.${formato}`);
    } catch {
      // El aviso muestra el motivo (p. ej. LibreOffice no instalado)
    } finally {
      this.ocupado.set(false);
    }
  }

  protected abrirVersion(): void {
    this.dlgVersion().nativeElement.showModal();
  }

  protected async guardarVersion(comentario: string): Promise<void> {
    this.dlgVersion().nativeElement.close();
    await this.accion(async () => {
      const v = await firstValueFrom(this.actaApi.guardarVersion(Number(this.id()), comentario.trim() || null));
      this.aviso.ok(`Versión ${v.numero} guardada.`);
      await this.recargar();
    });
  }

  // ---------- validación

  protected abrirValidar(): void {
    this.contrastada.set(false);
    this.dlgValidar().nativeElement.showModal();
  }

  protected async validar(comentario: string): Promise<void> {
    if (!this.contrastada()) return;
    this.dlgValidar().nativeElement.close();
    await this.accion(async () => {
      this.acta.set(await firstValueFrom(this.actaApi.validar(Number(this.id()), true, comentario.trim() || null)));
      this.aviso.ok('Acta validada. Ya puedes descargarla para la firma.');
      await this.actual.cargar(Number(this.id()));
      this.alertas.set([]);
    });
  }

  protected abrirReabrir(): void {
    this.dlgReabrir().nativeElement.showModal();
  }

  protected async reabrir(motivo: string): Promise<void> {
    if (!motivo.trim()) return;
    this.dlgReabrir().nativeElement.close();
    await this.accion(async () => {
      this.acta.set(await firstValueFrom(this.actaApi.reabrir(Number(this.id()), motivo.trim())));
      this.aviso.ok('El acta volvió a borrador.');
      await this.actual.cargar(Number(this.id()));
      this.recargarAlertas();
    });
  }

  // ---------- datos manuales

  protected async guardarManuales(cambio: {
    horaInicio?: string; horaFin?: string; notaPie?: string; fechaEstrado?: string; horaEstrado?: string;
  }): Promise<void> {
    const d = this.d();
    if (!d) return;
    const vacio = (s: string | null | undefined) => (s ? s : null);
    try {
      this.actual.fijar(await firstValueFrom(this.audienciaApi.datosManuales(d.id, {
        horaInicio: vacio(cambio.horaInicio ?? hhmm(d.horaInicio)),
        horaFin: vacio(cambio.horaFin ?? hhmm(d.horaFin)),
        notaPie: vacio(cambio.notaPie ?? d.notaPie),
        fechaEstrado: vacio(cambio.fechaEstrado ?? d.fechaEstrado),
        horaEstrado: vacio(cambio.horaEstrado ?? hhmm(d.horaEstrado)),
      })));
      // Las horas van en letras y la nota al pie dentro del acta: se vuelve a armar
      await this.recargar();
    } catch {
      this.actual.fijar({ ...d });
    }
  }

  /** Hora de cierre = inicio + duración de la grabación. */
  protected calcularCierre(): void {
    const d = this.d();
    const seg = d?.grabacion?.duracionAudioSeg ?? d?.duracionTranscripcionSeg;
    if (!d?.horaInicio || !seg) return;
    const [h, m] = d.horaInicio.split(':').map(Number);
    const total = h * 60 + m + Math.ceil(seg / 60);
    const fin = `${String(Math.floor(total / 60) % 24).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
    void this.guardarManuales({ horaFin: fin });
  }

  // ---------- navegación y alertas

  protected irA(intervencionId: number | null): void {
    if (!intervencionId || this.validada()) return;
    void this.router.navigate(['/audiencias', this.id(), 'revision'], { queryParams: { foco: intervencionId } });
  }

  protected irAlerta(a: Alerta): void {
    if (a.destino.vista === 'EXPEDIENTE') void this.router.navigate(['/audiencias', this.id(), 'expediente']);
    else if (a.destino.vista === 'REVISION') {
      void this.router.navigate(['/audiencias', this.id(), 'revision'],
        { queryParams: a.destino.intervencionId ? { foco: a.destino.intervencionId } : {} });
    } else if (a.destino.campo) {
      document.getElementById('campo-' + a.destino.campo)?.focus();
    }
  }

  protected async alternarRevisada(a: Alerta): Promise<void> {
    try {
      await firstValueFrom(a.revisada
        ? this.revisionApi.desmarcarRevisada(Number(this.id()), a.clave)
        : this.revisionApi.marcarRevisada(Number(this.id()), a.clave));
      this.recargarAlertas();
    } catch {
      // El aviso muestra el motivo
    }
  }

  // ---------- presentación

  protected procedencia(e: ActaDocumento): string {
    return e.tabla.find(f => f.etiqueta === 'PROCEDENCIA')?.valor ?? '________';
  }

  protected claseOrigen(t: Trozo): string {
    return t.origen === 'FIJO' ? 'o-f' : t.origen === 'EXPEDIENTE' ? 'o-a' : 'o-m';
  }

  protected etiquetaOrigen(o: OrigenTexto | null): string {
    return o ? ORIGEN_TEXTO[o] : 'Falta';
  }

  protected corta(sha: string | null): string {
    return sha ? sha.slice(0, 12) : '';
  }

  // ---------- carga

  private async cargar(id: number): Promise<void> {
    this.cargando.set(true);
    try {
      const [a] = await Promise.all([
        firstValueFrom(this.actaApi.obtener(id)),
        this.actual.id() === id ? Promise.resolve() : this.actual.cargar(id),
      ]);
      this.acta.set(a);
      if (!a.validada) this.recargarAlertas();
    } catch {
      // El aviso muestra el motivo
    } finally {
      this.cargando.set(false);
    }
  }

  private async recargar(): Promise<void> {
    this.acta.set(await firstValueFrom(this.actaApi.obtener(Number(this.id()))));
    if (!this.validada()) this.recargarAlertas();
  }

  private recargarAlertas(): void {
    this.revisionApi.alertas(Number(this.id())).subscribe({ next: a => this.alertas.set(a), error: () => undefined });
  }

  private async accion(f: () => Promise<void>): Promise<void> {
    this.ocupado.set(true);
    try {
      await f();
    } catch {
      // El aviso muestra el motivo
    } finally {
      this.ocupado.set(false);
    }
  }
}
