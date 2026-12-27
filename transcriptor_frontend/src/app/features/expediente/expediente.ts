import { HttpEventType } from '@angular/common/http';
import { Component, DestroyRef, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormArray, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AudienciaApi } from '../../core/api';
import { AudienciaActual } from '../../core/audiencia-actual';
import { AvisoService } from '../../core/aviso';
import {
  AbogadoRequest, Apelante, Asistencia, AudienciaDetalle, AudienciaRequest, DatosVistaRequest, EstadoGrabacion,
  EstadoTrabajo, Lado, ParteRequest, PasoPipeline, TipoRepresentante, TipoResolucion, TipoTrabajo,
} from '../../core/modelos';
import { Cabecera } from '../../shared/cabecera';
import { tamano, tc } from '../../shared/formato';
import { indiceDirector } from '../../shared/roles';

const ESTADO_GRABACION: Record<EstadoGrabacion, string> = {
  RECIBIDA: 'Recibida, en espera de conversión', PROCESANDO: 'Convirtiendo a audio', ALMACENADA: 'Audio listo', ERROR: 'Error al convertir',
};
const ESTADO_TRABAJO: Record<EstadoTrabajo, string> = {
  EN_COLA: 'En cola', EN_PROCESO: 'En proceso', TERMINADO: 'Terminado', FALLIDO: 'Falló', CANCELADO: 'Cancelado',
};
const TIPO_TRABAJO: Record<TipoTrabajo, string> = {
  TRANSCRIPCION: 'Transcripción y hablantes', ANALISIS_IA: 'Clasificación y redacción con IA', REDACCION: 'Redacción con IA',
};
const PASO: Record<PasoPipeline, string> = {
  PREP: 'preparación del audio', ASR: 'transcripción', DIARIZACION: 'separación de hablantes', UNION: 'unión',
  CLASIFICACION: 'clasificación de actos', REDACCION: 'redacción',
};
const ASISTENCIA: { clave: keyof Asistencia; etiqueta: string }[] = [
  { clave: 'abogadoDemandante', etiqueta: 'Abogado del demandante' },
  { clave: 'demandante', etiqueta: 'Demandante' },
  { clave: 'abogadoDemandado', etiqueta: 'Abogado del demandado' },
  { clave: 'demandado', etiqueta: 'Demandado' },
];

@Component({
  selector: 'app-expediente',
  imports: [ReactiveFormsModule, RouterLink, Cabecera],
  templateUrl: './expediente.html',
})
export class ExpedientePagina {
  /** Parámetro de la ruta; sin él es una audiencia nueva. */
  readonly id = input<string>();

  private readonly fb = inject(NonNullableFormBuilder);
  private readonly api = inject(AudienciaApi);
  private readonly router = inject(Router);
  private readonly aviso = inject(AvisoService);
  protected readonly actual = inject(AudienciaActual);

  protected readonly d = this.actual.detalle;
  protected readonly nueva = computed(() => !this.id());
  protected readonly guardando = signal(false);
  protected readonly progreso = signal<number | null>(null);

  protected readonly form = this.fb.group({
    numeroExpediente: ['', [Validators.required, Validators.maxLength(40)]],
    materia: ['', Validators.maxLength(200)],
    proceso: ['', Validators.maxLength(200)],
    procedencia: ['', Validators.maxLength(200)],
    resolucionApelada: ['', Validators.maxLength(150)],
    fechaHora: ['', Validators.required],
    orden: this.fb.control<number | null>(null),
    relator: ['', Validators.maxLength(200)],
    secretario: ['', Validators.maxLength(200)],
    colegiado: this.fb.array([this.fb.control(''), this.fb.control(''), this.fb.control('')]),
    demandantes: this.fb.array([this.parte()]),
    demandados: this.fb.array([this.parte()]),
    abogados: this.fb.array([this.abogado('DEMANDANTE'), this.abogado('DEMANDADO')]),
  });

  protected readonly asistencia = ASISTENCIA;
  protected readonly cargosColegiado = ['Presidente', 'Primer integrante', 'Segundo integrante'];
  protected readonly tc = tc;
  protected readonly tamano = tamano;
  protected readonly estadoGrabacion = ESTADO_GRABACION;
  protected readonly estadoTrabajo = ESTADO_TRABAJO;
  protected readonly tipoTrabajo = TIPO_TRABAJO;
  protected readonly paso = PASO;

  protected readonly director = computed(() => {
    const d = this.d();
    return d ? d.colegiado.findIndex(m => m.directorDebates) : -1;
  });
  protected readonly directorSupuesto = computed(() => {
    const d = this.d();
    return d && d.colegiado.length ? d.colegiado[indiceDirector(d)].nombre : '';
  });
  protected readonly puedeSubir = computed(() => {
    const d = this.d();
    if (!d || d.estado === 'VALIDADA' || this.progreso() != null) return false;
    return d.grabacion?.estado !== 'RECIBIDA' && d.grabacion?.estado !== 'PROCESANDO' && d.trabajo?.estado !== 'EN_PROCESO';
  });

  constructor() {
    effect(() => {
      const id = this.id();
      untracked(() => (id ? this.cargar(Number(id)) : this.prepararNueva()));
    });
    // Mientras el servidor convierte o el PC transcribe, se consulta el avance
    const t = setInterval(() => {
      const d = this.d();
      if (d && this.id() && this.actual.procesando()) void this.actual.cargar(d.id).catch(() => undefined);
    }, 5000);
    inject(DestroyRef).onDestroy(() => clearInterval(t));
  }

  // ---------- datos del distribuidor

  protected get colegiado(): FormArray {
    return this.form.controls.colegiado;
  }

  protected partes(lado: Lado): FormArray<ReturnType<ExpedientePagina['parte']>> {
    return lado === 'DEMANDANTE' ? this.form.controls.demandantes : this.form.controls.demandados;
  }

  protected get abogados(): FormArray<ReturnType<ExpedientePagina['abogado']>> {
    return this.form.controls.abogados;
  }

  protected agregarParte(lado: Lado): void {
    this.partes(lado).push(this.parte());
  }

  protected agregarAbogado(lado: Lado): void {
    this.abogados.push(this.abogado(lado));
  }

  protected async guardar(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.aviso.error('Completa el número de expediente, la fecha y hora, y al menos un demandante y un demandado.');
      return;
    }
    this.guardando.set(true);
    try {
      const r = this.request();
      if (this.nueva()) {
        const d = await firstValueFrom(this.api.crear(r));
        this.aviso.ok('Audiencia creada.');
        await this.router.navigate(['/audiencias', d.id, 'expediente'], { replaceUrl: true });
      } else {
        const d = await firstValueFrom(this.api.actualizar(Number(this.id()), r));
        this.actual.fijar(d);
        this.llenar(d);
        this.aviso.ok('Datos del distribuidor guardados.');
      }
    } catch {
      // El aviso ya muestra el error del servidor
    } finally {
      this.guardando.set(false);
    }
  }

  // ---------- datos de la vista: se guardan al cambiar

  protected async cambiarVista(cambio: Partial<DatosVistaRequest>): Promise<void> {
    const d = this.d();
    if (!d) return;
    const r: DatosVistaRequest = {
      tipoResolucion: d.tipoResolucion,
      apelante: d.apelante,
      indiceDirector: this.director() >= 0 ? this.director() : null,
      asistencia: d.asistencia ?? { abogadoDemandante: null, demandante: null, abogadoDemandado: null, demandado: null },
      ...cambio,
    };
    try {
      this.actual.fijar(await firstValueFrom(this.api.datosVista(d.id, r)));
    } catch {
      this.actual.fijar({ ...d }); // devuelve los selectores al valor guardado
    }
  }

  protected tipoResolucion(v: string): void {
    void this.cambiarVista({ tipoResolucion: (v || null) as TipoResolucion | null });
  }

  protected apelante(v: string): void {
    void this.cambiarVista({ apelante: (v || null) as Apelante | null });
  }

  protected fijarDirector(v: string): void {
    void this.cambiarVista({ indiceDirector: v === '' ? null : Number(v) });
  }

  protected valorAsistencia(clave: keyof Asistencia): string {
    const v = this.d()?.asistencia?.[clave];
    return v == null ? '' : String(v);
  }

  protected fijarAsistencia(clave: keyof Asistencia, v: string): void {
    const actual = this.d()?.asistencia ?? { abogadoDemandante: null, demandante: null, abogadoDemandado: null, demandado: null };
    void this.cambiarVista({ asistencia: { ...actual, [clave]: v === '' ? null : v === 'true' } });
  }

  // ---------- grabación

  protected subir(evento: Event): void {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0];
    entrada.value = '';
    const d = this.d();
    if (!archivo || !d) return;
    this.progreso.set(0);
    this.api.subirGrabacion(d.id, archivo).subscribe({
      next: e => {
        if (e.type === HttpEventType.UploadProgress && e.total) {
          this.progreso.set(Math.round((e.loaded / e.total) * 100));
        } else if (e.type === HttpEventType.Response) {
          this.progreso.set(null);
          this.aviso.ok('Video recibido. El servidor lo convierte a audio y lo pone en cola.');
          void this.actual.cargar(d.id);
        }
      },
      error: () => this.progreso.set(null),
    });
  }

  // ---------- privados

  private async cargar(id: number): Promise<void> {
    try {
      this.llenar(await this.actual.cargar(id));
    } catch {
      await this.router.navigate(['/']);
    }
  }

  private prepararNueva(): void {
    this.actual.limpiar();
    this.form.enable();
  }

  private llenar(d: AudienciaDetalle): void {
    const e = d.expediente;
    const nombres = d.colegiado.map(m => m.nombre);
    while (nombres.length < 3) nombres.push('');
    this.form.setControl('colegiado', this.fb.array(nombres.map(n => this.fb.control(n))));
    const partes = (lado: Lado) => {
      const p = e.partes.filter(x => x.lado === lado);
      return this.fb.array(p.length ? p.map(x => this.parte(x)) : [this.parte()]);
    };
    this.form.setControl('demandantes', partes('DEMANDANTE'));
    this.form.setControl('demandados', partes('DEMANDADO'));
    this.form.setControl('abogados', this.fb.array(d.abogados.map(a => this.abogado(a.lado, a))));
    this.form.patchValue({
      numeroExpediente: e.numero, materia: e.materia ?? '', proceso: e.proceso ?? '', procedencia: e.procedencia ?? '',
      resolucionApelada: e.resolucionApelada ?? '', fechaHora: d.fechaHora.slice(0, 16), orden: d.orden,
      relator: d.relator ?? '', secretario: d.secretario ?? '',
    });
    if (d.estado === 'VALIDADA') this.form.disable();
    else this.form.enable();
    this.form.markAsPristine();
  }

  private request(): AudienciaRequest {
    const v = this.form.getRawValue();
    const nulo = (s: string) => (s.trim() ? s.trim() : null);
    const partes = (lista: typeof v.demandantes): ParteRequest[] => lista
      .filter(p => p.nombre.trim())
      .map(p => ({ nombre: p.nombre.trim(), documento: nulo(p.documento), domicilioProcesal: nulo(p.domicilioProcesal) }));
    return {
      numeroExpediente: v.numeroExpediente.trim(),
      materia: nulo(v.materia), proceso: nulo(v.proceso), procedencia: nulo(v.procedencia),
      resolucionApelada: nulo(v.resolucionApelada),
      fechaHora: v.fechaHora,
      orden: v.orden,
      relator: nulo(v.relator), secretario: nulo(v.secretario),
      colegiado: v.colegiado.map(n => n.trim()).filter(Boolean),
      demandantes: partes(v.demandantes),
      demandados: partes(v.demandados),
      abogados: v.abogados.filter(a => a.nombre.trim()).map((a): AbogadoRequest => ({
        lado: a.lado, tipo: a.tipo, nombre: a.nombre.trim(), colegiatura: nulo(a.colegiatura),
        casillaElectronica: nulo(a.casillaElectronica), casillaJudicial: nulo(a.casillaJudicial),
        telefono: nulo(a.telefono), asistio: a.asistio,
      })),
    };
  }

  private parte(p?: { nombre: string; documento: string | null; domicilioProcesal: string | null }) {
    return this.fb.group({
      nombre: [p?.nombre ?? '', [Validators.required, Validators.maxLength(300)]],
      documento: [p?.documento ?? '', Validators.maxLength(15)],
      domicilioProcesal: [p?.domicilioProcesal ?? '', Validators.maxLength(300)],
    });
  }

  private abogado(lado: Lado, a?: Omit<AbogadoRequest, 'lado'>) {
    return this.fb.group({
      lado: this.fb.control<Lado>(lado),
      tipo: this.fb.control<TipoRepresentante>(a?.tipo ?? 'ABOGADO'),
      nombre: [a?.nombre ?? '', Validators.maxLength(200)],
      colegiatura: [a?.colegiatura ?? '', Validators.maxLength(30)],
      casillaElectronica: [a?.casillaElectronica ?? '', Validators.maxLength(30)],
      casillaJudicial: [a?.casillaJudicial ?? '', Validators.maxLength(30)],
      telefono: [a?.telefono ?? '', Validators.maxLength(30)],
      asistio: this.fb.control<boolean | null>(a?.asistio ?? null),
    });
  }
}

