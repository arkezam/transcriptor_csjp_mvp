import { HttpClient, HttpEvent, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, shareReplay } from 'rxjs';
import {
  Acta, ActaVersion, Alerta, AudienciaDetalle, FormatoActa, Marcador, Plantilla, AudienciaRequest, BandejaFila, Catalogo, ConteoEstado, DatosManualesRequest,
  DatosVistaRequest, EstadoAudiencia, Grabacion, Intervencion, IntervencionRequest, Pagina, Rol, Trabajo,
  Transcripcion, ImportacionAgenda, CorreccionResultado, EntradaGlosario, GlosarioRequest,
} from './modelos';

export interface FiltroBandeja {
  estado?: EstadoAudiencia | '';
  texto?: string;
  desde?: string;
  hasta?: string;
  pagina?: number;
  tamano?: number;
}

/** Bandeja, ficha, datos de la vista y grabaciones. */
@Injectable({ providedIn: 'root' })
export class AudienciaApi {
  private readonly http = inject(HttpClient);

  bandeja(f: FiltroBandeja): Observable<Pagina<BandejaFila>> {
    let params = new HttpParams().set('page', f.pagina ?? 0).set('size', f.tamano ?? 50);
    if (f.estado) params = params.set('estado', f.estado);
    if (f.texto?.trim()) params = params.set('texto', f.texto.trim());
    if (f.desde) params = params.set('desde', f.desde);
    if (f.hasta) params = params.set('hasta', f.hasta);
    return this.http.get<Pagina<BandejaFila>>('/api/audiencias', { params });
  }

  cifras(): Observable<ConteoEstado[]> {
    return this.http.get<ConteoEstado[]>('/api/audiencias/cifras');
  }

  obtener(id: number): Observable<AudienciaDetalle> {
    return this.http.get<AudienciaDetalle>(`/api/audiencias/${id}`);
  }

  crear(r: AudienciaRequest): Observable<AudienciaDetalle> {
    return this.http.post<AudienciaDetalle>('/api/audiencias', r);
  }

  actualizar(id: number, r: AudienciaRequest): Observable<AudienciaDetalle> {
    return this.http.put<AudienciaDetalle>(`/api/audiencias/${id}`, r);
  }

  datosVista(id: number, r: DatosVistaRequest): Observable<AudienciaDetalle> {
    return this.http.put<AudienciaDetalle>(`/api/audiencias/${id}/datos-vista`, r);
  }

  datosManuales(id: number, r: DatosManualesRequest): Observable<AudienciaDetalle> {
    return this.http.put<AudienciaDetalle>(`/api/audiencias/${id}/datos-manuales`, r);
  }

  /** Eventos de progreso de la subida; el último trae la grabación registrada. */
  subirGrabacion(id: number, archivo: File): Observable<HttpEvent<Grabacion>> {
    const datos = new FormData();
    datos.append('archivo', archivo, archivo.name);
    return this.http.post<Grabacion>(`/api/audiencias/${id}/grabaciones`, datos, {
      reportProgress: true,
      observe: 'events',
    });
  }

  urlAudio(uuid: string): string {
    return `/api/grabaciones/${encodeURIComponent(uuid)}/audio`;
  }
}

/** Pantalla «Revisión» y trabajos de IA. */
@Injectable({ providedIn: 'root' })
export class RevisionApi {
  private readonly http = inject(HttpClient);

  transcripcion(id: number): Observable<Transcripcion> {
    return this.http.get<Transcripcion>(`/api/audiencias/${id}/transcripcion`);
  }

  voz(id: number, vozId: number, rol: Rol | null, indiceJuez: number | null, confirmada: boolean): Observable<Transcripcion> {
    return this.http.put<Transcripcion>(`/api/audiencias/${id}/voces/${vozId}`, { rol, indiceJuez, confirmada });
  }

  clasificar(id: number): Observable<Transcripcion> {
    return this.http.post<Transcripcion>(`/api/audiencias/${id}/clasificacion`, null);
  }

  intervencion(intervencionId: number, r: IntervencionRequest): Observable<Intervencion> {
    return this.http.put<Intervencion>(`/api/intervenciones/${intervencionId}`, r);
  }

  dividir(intervencionId: number, indicePalabra: number): Observable<Intervencion[]> {
    return this.http.post<Intervencion[]>(`/api/intervenciones/${intervencionId}/division`, { indicePalabra });
  }

  unirConAnterior(intervencionId: number): Observable<Intervencion> {
    return this.http.post<Intervencion>(`/api/intervenciones/${intervencionId}/union`, null);
  }

  /** Vuelve a corregir la audiencia con los nombres registrados y el glosario actual. */
  corregir(id: number) {
    return this.http.post<CorreccionResultado>(`/api/audiencias/${id}/correccion`, null);
  }

  deshacerCorreccion(intervencionId: number, grupo: number) {
    return this.http.delete<Intervencion>(`/api/intervenciones/${intervencionId}/correcciones/${grupo}`);
  }

  alertas(id: number): Observable<Alerta[]> {
    return this.http.get<Alerta[]>(`/api/audiencias/${id}/alertas`);
  }

  marcarRevisada(id: number, clave: string): Observable<void> {
    return this.http.put<void>(`/api/audiencias/${id}/alertas/${encodeURIComponent(clave)}/revisada`, null);
  }

  desmarcarRevisada(id: number, clave: string): Observable<void> {
    return this.http.delete<void>(`/api/audiencias/${id}/alertas/${encodeURIComponent(clave)}/revisada`);
  }

  analisisIa(id: number): Observable<Trabajo> {
    return this.http.post<Trabajo>(`/api/audiencias/${id}/analisis-ia`, null);
  }

  redaccionIa(id: number, intervencionesIds: number[] = []): Observable<Trabajo> {
    return this.http.post<Trabajo>(`/api/audiencias/${id}/redaccion-ia`, { intervencionesIds });
  }
}

/** Pantalla «Acta»: vista previa, versiones, validación y descargas. */
@Injectable({ providedIn: 'root' })
export class ActaApi {
  private readonly http = inject(HttpClient);

  obtener(id: number): Observable<Acta> {
    return this.http.get<Acta>(`/api/audiencias/${id}/acta`);
  }

  guardarVersion(id: number, comentario: string | null): Observable<ActaVersion> {
    return this.http.post<ActaVersion>(`/api/audiencias/${id}/acta/versiones`, { comentario });
  }

  validar(id: number, contrastada: boolean, comentario: string | null): Observable<Acta> {
    return this.http.post<Acta>(`/api/audiencias/${id}/acta/validacion`, { contrastada, comentario });
  }

  reabrir(id: number, motivo: string): Observable<Acta> {
    return this.http.post<Acta>(`/api/audiencias/${id}/acta/reapertura`, { motivo });
  }

  /** numero null: el acta vigente (la validada o el borrador al día). */
  descargar(id: number, formato: FormatoActa, numero: number | null = null): Observable<HttpResponse<Blob>> {
    const ruta = numero == null ? 'documento' : `versiones/${numero}/documento`;
    return this.http.get(`/api/audiencias/${id}/acta/${ruta}`, {
      params: { formato }, observe: 'response', responseType: 'blob',
    });
  }
}

/** Plantilla Word del acta de cada sala. */
@Injectable({ providedIn: 'root' })
export class PlantillaApi {
  private readonly http = inject(HttpClient);

  listar(): Observable<Plantilla[]> {
    return this.http.get<Plantilla[]>('/api/plantillas');
  }

  marcadores(): Observable<Marcador[]> {
    return this.http.get<Marcador[]>('/api/plantillas/marcadores');
  }

  descargar(salaId: number): Observable<HttpResponse<Blob>> {
    return this.http.get(`/api/plantillas/${salaId}/archivo`, { observe: 'response', responseType: 'blob' });
  }

  subir(salaId: number, archivo: File): Observable<Plantilla> {
    const datos = new FormData();
    datos.append('archivo', archivo);
    return this.http.post<Plantilla>(`/api/plantillas/${salaId}`, datos);
  }

  restaurar(salaId: number): Observable<Plantilla> {
    return this.http.post<Plantilla>(`/api/plantillas/${salaId}/restauracion`, null);
  }
}

/** Importación de las planillas PDF que emite la intranet. */
@Injectable({ providedIn: 'root' })
export class GlosarioApi {
  private readonly http = inject(HttpClient);

  listar() {
    return this.http.get<EntradaGlosario[]>('/api/glosario');
  }

  crear(r: GlosarioRequest) {
    return this.http.post<EntradaGlosario>('/api/glosario', r);
  }

  actualizar(id: number, r: GlosarioRequest) {
    return this.http.put<EntradaGlosario>(`/api/glosario/${id}`, r);
  }

  borrar(id: number) {
    return this.http.delete<void>(`/api/glosario/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class AgendaApi {
  private readonly http = inject(HttpClient);

  /** simular: solo dice qué haría, sin guardar. */
  importarPdf(archivos: File[], simular: boolean): Observable<ImportacionAgenda> {
    const datos = new FormData();
    archivos.forEach(a => datos.append('archivos', a, a.name));
    return this.http.post<ImportacionAgenda>('/api/agenda/importar-pdf', datos, { params: { simular } });
  }
}

/** Listas fijas: se piden una sola vez. */
@Injectable({ providedIn: 'root' })
export class CatalogoApi {
  private readonly http = inject(HttpClient);
  readonly catalogo$ = this.http.get<Catalogo>('/api/catalogos').pipe(shareReplay(1));
}
