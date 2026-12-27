import { AudienciaDetalle, Rol } from '../core/modelos';

export interface OpcionRol {
  valor: string;
  etiqueta: string;
}

/** Valor de un select de rol: «JUEZ:1», «RELATOR»… */
export function valorRol(rol: Rol | null, indiceJuez: number | null): string {
  if (!rol) return '';
  return rol === 'JUEZ' ? `JUEZ:${indiceJuez ?? 0}` : rol;
}

export function leerRol(valor: string): { rol: Rol | null; indiceJuez: number | null } {
  if (!valor) return { rol: null, indiceJuez: null };
  if (valor.startsWith('JUEZ:')) return { rol: 'JUEZ', indiceJuez: Number(valor.slice(5)) };
  return { rol: valor as Rol, indiceJuez: null };
}

/** Quién dirige el debate; si no se marcó, el primer integrante (como el backend). */
export function indiceDirector(d: AudienciaDetalle): number {
  const i = d.colegiado.findIndex(m => m.directorDebates);
  return i >= 0 ? i : d.colegiado.length > 1 ? 1 : 0;
}

/** Opciones con el nombre de cada persona convocada. */
export function opcionesRol(d: AudienciaDetalle): OpcionRol[] {
  const dir = indiceDirector(d);
  const nombres = (lado: string) => d.expediente.partes.filter(p => p.lado === lado).map(p => p.nombre).join(' / ');
  const abogados = (lado: string) => d.abogados.filter(a => a.lado === lado).map(a => a.nombre).join(' / ');
  const o: OpcionRol[] = d.colegiado.map((m, i) => ({
    valor: `JUEZ:${i}`,
    etiqueta: `${i === dir ? 'Director de Debates' : i === 0 ? 'Presidente de Sala' : 'Juez Superior'} · ${m.nombre}`,
  }));
  o.push(
    { valor: 'RELATOR', etiqueta: 'Relator · ' + (d.relator || 'sin nombre') },
    { valor: 'SECRETARIO', etiqueta: 'Secretario(a) · ' + (d.secretario || 'sin nombre') },
    { valor: 'ABOGADO_DEMANDANTE', etiqueta: 'Abogado demandante · ' + (abogados('DEMANDANTE') || 'sin nombre') },
    { valor: 'DEMANDANTE', etiqueta: 'Parte demandante · ' + (nombres('DEMANDANTE') || 'sin nombre') },
    { valor: 'ABOGADO_DEMANDADO', etiqueta: 'Abogado demandado · ' + (abogados('DEMANDADO') || 'sin nombre') },
    { valor: 'DEMANDADO', etiqueta: 'Parte demandada · ' + (nombres('DEMANDADO') || 'sin nombre') },
    { valor: 'OTRO', etiqueta: 'Otra voz o ruido' },
  );
  return o;
}
