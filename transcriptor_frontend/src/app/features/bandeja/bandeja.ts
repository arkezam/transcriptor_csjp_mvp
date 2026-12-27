import { Component, DestroyRef, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, debounceTime, firstValueFrom, of, switchMap } from 'rxjs';
import { AgendaApi, AudienciaApi, FiltroBandeja } from '../../core/api';
import { AudienciaActual } from '../../core/audiencia-actual';
import { AccionImportacion, BandejaFila, ConteoEstado, EstadoAudiencia, ImportacionAgenda, Pagina } from '../../core/modelos';
import { AvisoService } from '../../core/aviso';
import { CatalogoService } from '../../core/catalogo';
import { EstadoChip } from '../../shared/estado';
import { fechaCorta, hora } from '../../shared/formato';

const EN_PROCESO: EstadoAudiencia[] = ['PREPARANDO_AUDIO', 'EN_COLA', 'TRANSCRIBIENDO', 'ANALIZANDO'];

@Component({
  selector: 'app-bandeja',
  imports: [RouterLink, EstadoChip],
  templateUrl: './bandeja.html',
})
export class BandejaPagina {
  private readonly api = inject(AudienciaApi);
  private readonly agendaApi = inject(AgendaApi);
  private readonly aviso = inject(AvisoService);
  protected readonly catalogo = inject(CatalogoService);

  protected readonly texto = signal('');
  protected readonly estado = signal<EstadoAudiencia | ''>('');
  protected readonly desde = signal('');
  protected readonly hasta = signal('');
  protected readonly pagina = signal(0);
  private readonly refresco = signal(0);

  private readonly filtro = computed<FiltroBandeja & { n: number }>(() => ({
    texto: this.texto(), estado: this.estado(), desde: this.desde(), hasta: this.hasta(), pagina: this.pagina(), n: this.refresco(),
  }));

  protected readonly resultado = toSignal<Pagina<BandejaFila> | null>(
    toObservable(this.filtro).pipe(
      debounceTime(250),
      switchMap(f => this.api.bandeja(f).pipe(catchError(() => of(null)))),
    ),
    { initialValue: null },
  );

  private readonly conteo = toSignal<ConteoEstado[] | null>(
    toObservable(this.refresco).pipe(switchMap(() => this.api.cifras().pipe(catchError(() => of(null))))),
    { initialValue: null },
  );

  protected readonly cifras = computed(() => {
    const c = this.conteo() ?? [];
    const n = (...e: EstadoAudiencia[]) => c.filter(x => e.includes(x.estado)).reduce((s, x) => s + x.total, 0);
    return { revisar: n('POR_REVISAR'), identificar: n('POR_IDENTIFICAR'), proceso: n(...EN_PROCESO), validadas: n('VALIDADA') };
  });

  protected readonly fechaCorta = fechaCorta;
  protected readonly hora = hora;

  constructor() {
    inject(AudienciaActual).limpiar();
    // La transcripción avanza en el PC con GPU: la bandeja se actualiza sola
    const t = setInterval(() => this.refresco.update(n => n + 1), 20000);
    inject(DestroyRef).onDestroy(() => clearInterval(t));
  }

  // ---------- importar la agenda de la intranet

  private readonly dlgImportar = viewChild.required<ElementRef<HTMLDialogElement>>('dlgImportar');
  protected readonly archivos = signal<File[]>([]);
  protected readonly importacion = signal<ImportacionAgenda | null>(null);
  protected readonly ocupado = signal(false);

  protected abrirImportar(): void {
    this.archivos.set([]);
    this.importacion.set(null);
    this.dlgImportar().nativeElement.showModal();
  }

  /** Al elegir los PDF se muestra enseguida qué se haría con cada causa, sin guardar nada. */
  protected async elegir(e: Event): Promise<void> {
    const input = e.target as HTMLInputElement;
    const elegidos = Array.from(input.files ?? []);
    input.value = '';
    if (!elegidos.length) return;
    this.archivos.set(elegidos);
    await this.enviar(true);
  }

  protected async importar(): Promise<void> {
    await this.enviar(false);
    const r = this.importacion();
    if (r && !r.simulada) {
      this.aviso.ok(`Agenda importada: ${r.creadas} nuevas, ${r.actualizadas} completadas.`);
      this.refresco.update(n => n + 1);
    }
  }

  private async enviar(simular: boolean): Promise<void> {
    this.ocupado.set(true);
    try {
      this.importacion.set(await firstValueFrom(this.agendaApi.importarPdf(this.archivos(), simular)));
    } catch {
      // El aviso muestra el motivo
      if (simular) this.importacion.set(null);
    } finally {
      this.ocupado.set(false);
    }
  }

  protected etiquetaAccion(a: AccionImportacion, simulada: boolean): string {
    switch (a) {
      case 'CREADA': return simulada ? 'Se crea' : 'Creada';
      case 'ACTUALIZADA': return simulada ? 'Se completa' : 'Completada';
      case 'SIN_CAMBIOS': return 'Sin cambios';
      case 'OMITIDA': return 'Omitida';
    }
  }

  protected filtrar(cambio: () => void): void {
    cambio();
    this.pagina.set(0);
  }

  protected accion(f: BandejaFila): { texto: string; ruta: string; pri: boolean } {
    if (f.estado === 'VALIDADA') return { texto: 'Ver acta', ruta: `/audiencias/${f.id}/acta`, pri: false };
    if (f.estado === 'POR_REVISAR' || f.estado === 'POR_IDENTIFICAR' || f.estado === 'ANALIZANDO') {
      return { texto: 'Revisar', ruta: `/audiencias/${f.id}/revision`, pri: f.estado !== 'ANALIZANDO' };
    }
    return { texto: 'Preparar', ruta: `/audiencias/${f.id}/expediente`, pri: false };
  }
}
