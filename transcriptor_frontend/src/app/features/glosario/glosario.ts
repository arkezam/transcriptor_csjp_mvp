import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GlosarioApi } from '../../core/api';
import { AvisoService } from '../../core/aviso';
import { EntradaGlosario, GlosarioRequest } from '../../core/modelos';

interface Borrador {
  correcto: string;
  variantes: string;
  nota: string;
}

/** Glosario de Relatoría: términos y cómo los escribe mal la transcripción. */
@Component({
  selector: 'app-glosario',
  template: `
    <div class="cab">
      <div>
        <h1>Glosario</h1>
        <p class="ayuda">Lo que la transcripción suele escribir mal y cómo debe quedar. Se corrige solo al llegar cada transcripción;
          en una audiencia ya transcrita, pulsa «Volver a corregir» en Revisión.</p>
      </div>
    </div>

    <div class="pagina-simple">
      <section class="tarjeta">
        <h2>Agregar</h2>
        <form class="glos-form" (submit)="$event.preventDefault(); crear()">
          <label>Debe decir
            <input maxlength="200" placeholder="demandada" [value]="nuevo().correcto" (input)="campo('correcto', $any($event.target).value)">
          </label>
          <label>Se transcribe como <small>(separa varias con «;»)</small>
            <input maxlength="600" placeholder="de Mandada; de mandada" [value]="nuevo().variantes" (input)="campo('variantes', $any($event.target).value)">
          </label>
          <label>Nota <small>(opcional)</small>
            <input maxlength="300" [value]="nuevo().nota" (input)="campo('nota', $any($event.target).value)">
          </label>
          <button class="b" type="submit" [disabled]="!nuevo().correcto.trim() || ocupado()">Agregar</button>
        </form>
        <p class="ayuda">Sin «se transcribe como», el término se busca por parecido (por ejemplo «colegatura» → «colegiatura»).
          Los nombres de jueces, partes y abogados no hace falta agregarlos: se toman de cada audiencia.</p>
      </section>

      <section class="tarjeta">
        <h2>Términos <span class="cnt">{{ lista().length }}</span></h2>
        <table class="marcadores glos-tabla">
          <thead><tr><th>Debe decir</th><th>Se transcribe como</th><th>Nota</th><th>Activo</th><th></th></tr></thead>
          <tbody>
            @for (g of lista(); track g.id) {
              @if (editando() === g.id) {
                <tr>
                  <td><input maxlength="200" aria-label="Debe decir" [value]="borrador().correcto" (input)="campoBorrador('correcto', $any($event.target).value)"></td>
                  <td><input maxlength="600" aria-label="Se transcribe como" [value]="borrador().variantes" (input)="campoBorrador('variantes', $any($event.target).value)"></td>
                  <td><input maxlength="300" aria-label="Nota" [value]="borrador().nota" (input)="campoBorrador('nota', $any($event.target).value)"></td>
                  <td>{{ g.activo ? 'Sí' : 'No' }}</td>
                  <td class="acc">
                    <button class="b chico" type="button" [disabled]="!borrador().correcto.trim() || ocupado()" (click)="guardar(g)">Guardar</button>
                    <button class="b lig chico" type="button" (click)="editando.set(null)">Cancelar</button>
                  </td>
                </tr>
              } @else {
                <tr [class.inactivo]="!g.activo">
                  <td><b>{{ g.correcto }}</b></td>
                  <td>{{ g.variantes.length ? g.variantes.join(' · ') : 'por parecido' }}</td>
                  <td class="ayuda">{{ g.nota }}</td>
                  <td><input type="checkbox" [checked]="g.activo" [disabled]="ocupado()" [attr.aria-label]="'Activo: ' + g.correcto" (change)="alternar(g)"></td>
                  <td class="acc">
                    <button class="b lig chico" type="button" [disabled]="ocupado()" (click)="editar(g)">Editar</button>
                    <button class="b lig chico" type="button" [disabled]="ocupado()" (click)="borrar(g)">Borrar</button>
                  </td>
                </tr>
              }
            } @empty {
              <tr><td colspan="5" class="ayuda">{{ cargado() ? 'El glosario está vacío.' : 'Cargando…' }}</td></tr>
            }
          </tbody>
        </table>
      </section>
    </div>
  `,
})
export class GlosarioPagina {
  private readonly api = inject(GlosarioApi);
  private readonly aviso = inject(AvisoService);

  protected readonly lista = signal<EntradaGlosario[]>([]);
  protected readonly cargado = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly nuevo = signal<Borrador>({ correcto: '', variantes: '', nota: '' });
  protected readonly editando = signal<number | null>(null);
  protected readonly borrador = signal<Borrador>({ correcto: '', variantes: '', nota: '' });

  constructor() {
    void this.cargar();
  }

  protected campo(k: keyof Borrador, v: string): void {
    this.nuevo.update(b => ({ ...b, [k]: v }));
  }

  protected campoBorrador(k: keyof Borrador, v: string): void {
    this.borrador.update(b => ({ ...b, [k]: v }));
  }

  protected async crear(): Promise<void> {
    const b = this.nuevo();
    if (await this.ejecutar(() => firstValueFrom(this.api.crear(this.request(b, true))))) {
      this.nuevo.set({ correcto: '', variantes: '', nota: '' });
      this.aviso.ok(`«${b.correcto.trim()}» agregado al glosario.`);
    }
  }

  protected editar(g: EntradaGlosario): void {
    this.borrador.set({ correcto: g.correcto, variantes: g.variantes.join('; '), nota: g.nota ?? '' });
    this.editando.set(g.id);
  }

  protected async guardar(g: EntradaGlosario): Promise<void> {
    if (await this.ejecutar(() => firstValueFrom(this.api.actualizar(g.id, { ...this.request(this.borrador(), g.activo), version: g.version })))) {
      this.editando.set(null);
    }
  }

  protected async alternar(g: EntradaGlosario): Promise<void> {
    await this.ejecutar(() => firstValueFrom(this.api.actualizar(g.id, {
      correcto: g.correcto, variantes: g.variantes, activo: !g.activo, nota: g.nota, version: g.version,
    })));
  }

  protected async borrar(g: EntradaGlosario): Promise<void> {
    if (confirm(`¿Borrar «${g.correcto}» del glosario? Las correcciones ya hechas en las audiencias no cambian.`)) {
      await this.ejecutar(() => firstValueFrom(this.api.borrar(g.id)));
    }
  }

  private request(b: Borrador, activo: boolean): GlosarioRequest {
    return {
      correcto: b.correcto.trim(),
      variantes: b.variantes.split(';').map(v => v.trim()).filter(v => v),
      activo,
      nota: b.nota.trim() || null,
    };
  }

  private async cargar(): Promise<void> {
    try {
      this.lista.set(await firstValueFrom(this.api.listar()));
    } finally {
      this.cargado.set(true);
    }
  }

  /** Guarda y recarga la lista. false si el servidor rechazó el cambio (el aviso muestra el motivo). */
  private async ejecutar(accion: () => Promise<unknown>): Promise<boolean> {
    this.ocupado.set(true);
    try {
      await accion();
      await this.cargar();
      return true;
    } catch {
      await this.cargar();
      return false;
    } finally {
      this.ocupado.set(false);
    }
  }
}
