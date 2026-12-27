/* Espejo de los DTO de transcriptor_backend. Fechas: cadenas ISO tal como las envía Jackson. */

export type EstadoAudiencia =
  | 'PROGRAMADA' | 'PREPARANDO_AUDIO' | 'EN_COLA' | 'TRANSCRIBIENDO'
  | 'POR_IDENTIFICAR' | 'ANALIZANDO' | 'POR_REVISAR' | 'VALIDADA' | 'ERROR';
export type TipoResolucion = 'SENTENCIA' | 'AUTO';
export type Apelante = 'DEMANDANTE' | 'DEMANDADO' | 'AMBOS';
export type Lado = 'DEMANDANTE' | 'DEMANDADO';
export type TipoRepresentante = 'ABOGADO' | 'PROCURADOR' | 'APODERADO';
export type CargoColegiado = 'PRESIDENTE' | 'PRIMER_INTEGRANTE' | 'SEGUNDO_INTEGRANTE' | 'INTEGRANTE';
export type EstadoGrabacion = 'RECIBIDA' | 'PROCESANDO' | 'ALMACENADA' | 'ERROR';
export type TipoTrabajo = 'TRANSCRIPCION' | 'ANALISIS_IA' | 'REDACCION';
export type EstadoTrabajo = 'EN_COLA' | 'EN_PROCESO' | 'TERMINADO' | 'FALLIDO' | 'CANCELADO';
export type PasoPipeline = 'PREP' | 'ASR' | 'DIARIZACION' | 'UNION' | 'CLASIFICACION' | 'REDACCION';
export type Rol =
  | 'JUEZ' | 'RELATOR' | 'SECRETARIO' | 'ABOGADO_DEMANDANTE' | 'DEMANDANTE'
  | 'ABOGADO_DEMANDADO' | 'DEMANDADO' | 'OTRO';
export type Seccion = 'ACREDITACION' | 'INCIDENCIAS' | 'APELACION' | 'EMISION';
export type TipoRedaccion = 'FORMULA' | 'INFORME' | 'RESUMEN' | 'OFICIAL' | 'BREVE' | 'FUERA';
export type OrigenTexto = 'FORMULA' | 'IA' | 'MANUAL';
export type TipoActo =
  | 'PEDIR_ACREDITACION' | 'ACREDITACION_PARTE' | 'PEDIR_NOTIFICACION' | 'INFORME_NOTIFICACION' | 'CONTINUAR_AUDIENCIA'
  | 'PEDIR_INCIDENTES' | 'INFORME_INCIDENTE' | 'RESOLUCION' | 'CONCEDER_PALABRA' | 'TRASLADO'
  | 'ARGUMENTO' | 'REPLICA' | 'DUPLICA' | 'PREGUNTAR_MAGISTRADOS' | 'RESPUESTA_JUEZ' | 'PREGUNTA_JUEZ'
  | 'RESPUESTA' | 'PEDIR_APELACION' | 'INFORME_APELACION' | 'DIFERIR_FALLO' | 'AUTORIZA_CASILLA'
  | 'DISPOSICION' | 'INSTALACION' | 'CIERRE' | 'OMITIR' | 'NO_TRANSCRIBIBLE' | 'SIN_CLASIFICAR';

export interface Pagina<T> {
  contenido: T[];
  pagina: number;
  tamano: number;
  totalElementos: number;
  totalPaginas: number;
}

export interface ConteoEstado {
  estado: EstadoAudiencia;
  total: number;
}

export interface BandejaFila {
  id: number;
  numeroExpediente: string;
  demandantes: string;
  demandados: string;
  materia: string | null;
  fechaHora: string;
  orden: number | null;
  estado: EstadoAudiencia;
  estadoEtiqueta: string;
}

export interface Parte {
  id: number;
  lado: Lado;
  nombre: string;
  documento: string | null;
  domicilioProcesal: string | null;
}

export interface Expediente {
  id: number;
  numero: string;
  materia: string | null;
  proceso: string | null;
  procedencia: string | null;
  resolucionApelada: string | null;
  partes: Parte[];
}

export interface Abogado {
  id: number;
  lado: Lado;
  tipo: TipoRepresentante;
  nombre: string;
  colegiatura: string | null;
  casillaElectronica: string | null;
  casillaJudicial: string | null;
  /** Lo dice el abogado al acreditarse; no viene de la intranet. */
  telefono: string | null;
  /** null: no se indicó; el acta lo deduce de la acreditación. */
  asistio: boolean | null;
}

export interface MiembroColegiado {
  nombre: string;
  cargo: CargoColegiado;
  directorDebates: boolean;
}

/** null: Relatoría aún no lo marca. */
export interface Asistencia {
  abogadoDemandante: boolean | null;
  demandante: boolean | null;
  abogadoDemandado: boolean | null;
  demandado: boolean | null;
}

export interface Grabacion {
  uuid: string;
  nombreOriginal: string;
  tamanoBytes: number;
  estado: EstadoGrabacion;
  duracionAudioSeg: number | null;
  sha256Audio: string | null;
  error: string | null;
  creadoEn: string;
  procesadaEn: string | null;
}

export interface Trabajo {
  id: number;
  tipo: TipoTrabajo;
  estado: EstadoTrabajo;
  paso: PasoPipeline | null;
  avance: number;
  intentos: number;
  worker: string | null;
  plazoHasta: string | null;
  error: string | null;
}

export interface AudienciaDetalle {
  id: number;
  sala: string;
  idExterno: string | null;
  orden: number | null;
  /** Según la intranet: si las partes pidieron informe oral. */
  informeOral: boolean | null;
  fechaHora: string;
  estado: EstadoAudiencia;
  estadoEtiqueta: string;
  expediente: Expediente;
  relator: string | null;
  secretario: string | null;
  colegiado: MiembroColegiado[];
  abogados: Abogado[];
  tipoResolucion: TipoResolucion | null;
  apelante: Apelante | null;
  asistencia: Asistencia | null;
  horaInicio: string | null;
  horaFin: string | null;
  notaPie: string | null;
  /** Día y hora de la notificación por estrado a la parte que no autorizó casilla. */
  fechaEstrado: string | null;
  horaEstrado: string | null;
  avisos: string[];
  duracionTranscripcionSeg: number | null;
  porVecinoPct: number | null;
  clasificadaEn: string | null;
  modeloIa: string | null;
  grabacion: Grabacion | null;
  trabajo: Trabajo | null;
  validadaPor: string | null;
  validadaEn: string | null;
  literalEliminadoEn: string | null;
}

export interface ParteRequest {
  nombre: string;
  documento: string | null;
  domicilioProcesal: string | null;
}

export interface AbogadoRequest {
  lado: Lado;
  tipo: TipoRepresentante;
  nombre: string;
  colegiatura: string | null;
  casillaElectronica: string | null;
  casillaJudicial: string | null;
  telefono: string | null;
  asistio: boolean | null;
}

export interface AudienciaRequest {
  numeroExpediente: string;
  materia: string | null;
  proceso: string | null;
  procedencia: string | null;
  resolucionApelada: string | null;
  fechaHora: string;
  orden: number | null;
  relator: string | null;
  secretario: string | null;
  colegiado: string[];
  demandantes: ParteRequest[];
  demandados: ParteRequest[];
  abogados: AbogadoRequest[];
}

export interface DatosVistaRequest {
  tipoResolucion: TipoResolucion | null;
  apelante: Apelante | null;
  indiceDirector: number | null;
  asistencia: Asistencia;
}

export interface DatosManualesRequest {
  horaInicio: string | null;
  horaFin: string | null;
  notaPie: string | null;
  fechaEstrado: string | null;
  horaEstrado: string | null;
}

export interface Opcion {
  codigo: string;
  etiqueta: string;
}

export interface Acto {
  codigo: TipoActo;
  etiqueta: string;
  tipoRedaccion: TipoRedaccion;
  seccionPorDefecto: Seccion | null;
  requiereConfirmacion: boolean;
  requiereDestino: boolean;
  entraEnActa: boolean;
}

export interface Catalogo {
  estadosAudiencia: Opcion[];
  tiposResolucion: Opcion[];
  apelantes: Opcion[];
  lados: Opcion[];
  tiposRepresentante: Opcion[];
  roles: Opcion[];
  secciones: Opcion[];
  actos: Acto[];
  subtiposIncidencia: string[];
}

export type MotivoCorreccion = 'GLOSARIO' | 'NOMBRE' | 'EXPEDIENTE' | 'SEDE';

/** El corrector cambió esta palabra. antes: lo que transcribió el modelo (solo en la primera del grupo). */
export interface Correccion {
  grupo: number;
  motivo: MotivoCorreccion;
  antes?: Palabra[] | null;
}

export interface Palabra {
  texto: string;
  inicio: number;
  fin: number;
  prob?: number | null;
  correccion?: Correccion | null;
  /** Relatoría deshizo la corrección: el corrector no la vuelve a tocar. */
  sinCorregir?: boolean | null;
}

export interface EntradaGlosario {
  id: number;
  version: number;
  correcto: string;
  variantes: string[];
  activo: boolean;
  nota: string | null;
  actualizadoEn: string;
}

export interface GlosarioRequest {
  correcto: string;
  variantes: string[];
  activo: boolean;
  nota: string | null;
  version?: number | null;
}

export interface CorreccionResultado {
  correcciones: number;
  intervenciones: number;
}

export interface Voz {
  id: number;
  version: number;
  etiqueta: string;
  rol: Rol | null;
  indiceJuez: number | null;
  nombreEnActa: string | null;
  confirmada: boolean;
  rolSugerido: Rol | null;
  indiceJuezSugerido: number | null;
  motivoSugerencia: string | null;
  segundosHabla: number | null;
  intervenciones: number;
  muestraInicioSeg: number | null;
}

export interface Intervencion {
  id: number;
  version: number;
  orden: number;
  inicioSeg: number;
  finSeg: number;
  vozId: number | null;
  vozEtiqueta: string | null;
  rol: Rol | null;
  indiceJuez: number | null;
  rolCorregido: boolean;
  hablante: string;
  textoLiteral: string | null;
  palabras: Palabra[] | null;
  acto: TipoActo;
  actoEtiqueta: string;
  tipoRedaccion: TipoRedaccion;
  enActa: boolean;
  seccion: Seccion | null;
  destino: Lado | null;
  subtipoIncidencia: string | null;
  turno: TipoActo | null;
  clasificacionManual: boolean;
  textoActa: string | null;
  origenTexto: OrigenTexto | null;
  textoFormula: string | null;
  textoFinal: string;
  citas: string[] | null;
  confirmada: boolean;
}

export interface Transcripcion {
  audienciaId: number;
  estado: EstadoAudiencia;
  duracionSeg: number | null;
  porVecinoPct: number | null;
  modeloAsr: string | null;
  clasificadaEn: string | null;
  modeloIa: string | null;
  vocesConfirmadas: boolean;
  /** El acta se validó y se borró lo que se dijo: solo queda el texto del acta. */
  literalEliminado: boolean;
  voces: Voz[];
  intervenciones: Intervencion[];
  trabajo: Trabajo | null;
}

export interface IntervencionRequest {
  version: number | null;
  acto: TipoActo;
  seccion: Seccion | null;
  destino: Lado | null;
  subtipoIncidencia: string | null;
  turno: TipoActo | null;
  textoActa: string | null;
  confirmada: boolean;
  rolCorregido: Rol | null;
  indiceJuezCorregido: number | null;
}

export type NivelAlerta = 'BLOQUEA' | 'REVISAR';
export type VistaAlerta = 'EXPEDIENTE' | 'REVISION' | 'ACTA';

export interface Alerta {
  clave: string;
  nivel: NivelAlerta;
  titulo: string;
  detalle: string;
  destino: { vista: VistaAlerta; intervencionId: number | null; vozId: number | null; campo: string | null };
  revisada: boolean;
}

/** Error del backend en formato Problem Details (RFC 9457). */
export interface Problema {
  title?: string;
  detail?: string;
  status?: number;
}

// ---------- acta

/** NOTA: llamada a la nota al pie (texto «1»). */
export type OrigenDato = 'FIJO' | 'EXPEDIENTE' | 'MANUAL' | 'NOTA';
export type EstadoActa = 'BORRADOR' | 'VALIDADA';
export type FormatoActa = 'docx' | 'pdf';

/** texto null: falta el dato. */
export interface Trozo {
  texto: string | null;
  origen: OrigenDato;
  negrita: boolean;
}

export interface DatoActa {
  etiqueta: string;
  valor: string | null;
}

/** Una intervención (tiempo, quien, parrafos) o el bloque de asistencia de una parte (parte, datos). */
export interface FilaActa {
  intervencionId: number | null;
  tiempo: string | null;
  quien: string | null;
  parrafos: string[] | null;
  origen: OrigenTexto | null;
  parte: string | null;
  datos: DatoActa[] | null;
}

export interface SeccionActaDoc {
  titulo: string;
  filas: FilaActa[];
}

/** El acta armada por el servidor: la misma que irá al Word. */
export interface ActaDocumento {
  borrador: boolean;
  expediente: string;
  sala: string;
  sede: string;
  corte: string;
  fecha: string;
  titulo: string[];
  tabla: DatoActa[];
  apertura: Trozo[];
  jueces: Trozo[][];
  parrafos: Trozo[][];
  secciones: SeccionActaDoc[];
  cierre: Trozo[];
  notaPie: string | null;
}

export interface ActaVersion {
  id: number;
  numero: number;
  estado: EstadoActa;
  autor: string;
  creadaEn: string;
  comentario: string | null;
  sha256Documento: string | null;
}

export interface Acta {
  audienciaId: number;
  estado: EstadoAudiencia;
  validada: boolean;
  validadaPor: string | null;
  validadaEn: string | null;
  literalEliminadoEn: string | null;
  borraLiteralAlValidar: boolean;
  documento: ActaDocumento;
  versiones: ActaVersion[];
}

export interface Plantilla {
  salaId: number;
  sala: string;
  nombre: string;
  numeroVersion: number | null;
  actualizadaEn: string | null;
}

export interface Marcador {
  marcador: string;
  descripcion: string;
}

// ---------- Importación de las planillas PDF de la intranet

export type AccionImportacion = 'CREADA' | 'ACTUALIZADA' | 'SIN_CAMBIOS' | 'OMITIDA';

export interface ArchivoLeido {
  nombre: string;
  /** null: no es una planilla de la intranet. */
  tipo: string | null;
  causas: number;
  error: string | null;
}

export interface CausaImportada {
  audienciaId: number | null;
  orden: number | null;
  expediente: string;
  fechaHora: string;
  accion: AccionImportacion;
  cambios: string[];
  avisos: string[];
}

export interface ImportacionAgenda {
  simulada: boolean;
  sala: string;
  archivos: ArchivoLeido[];
  creadas: number;
  actualizadas: number;
  sinCambios: number;
  omitidas: number;
  causas: CausaImportada[];
  avisos: string[];
}
