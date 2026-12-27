import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { PlantillaApi } from '../../core/api';
import { AvisoService } from '../../core/aviso';
import { Marcador, Plantilla } from '../../core/modelos';
import { guardarArchivo } from '../../shared/descarga';
import { fechaCorta, hora } from '../../shared/formato';

/** Plantilla Word del acta: Relatoría la descarga, la ajusta en Word y la vuelve a subir. */
@Component({
  selector: 'app-plantilla',
  template: `
    <div class="cab">
      <div>
        <h1>Plantilla del acta</h1>
        <p class="ayuda">Membrete, logo, márgenes y fuente del Word. El texto del acta lo pone el sistema donde está <span class="mono">{{ '\${CUERPO}' }}</span>.</p>
      </div>
    </div>

    <div class="pagina-simple">
      @for (p of plantillas(); track p.salaId) {
        <section class="tarjeta">
          <h2>{{ p.sala }}</h2>
          <p>
            {{ p.nombre }}
            @if (p.numeroVersion) { · versión {{ p.numeroVersion }} · {{ fechaCorta(p.actualizadaEn) }}, {{ hora(p.actualizadaEn) }} }
            @else { · se crea al generar la primera acta }
          </p>
          <div class="bot">
            <button class="b" type="button" [disabled]="ocupado()" (click)="descargar(p)">Descargar</button>
            <label class="b" [class.desact]="ocupado()">
              Subir nueva versión
              <input type="file" accept=".docx,application/vnd.openxmlformats-officedocument.wordprocessingml.document" hidden
                     [disabled]="ocupado()" (change)="subir(p, $any($event.target))">
            </label>
            <button class="b lig" type="button" [disabled]="ocupado()" (click)="restaurar(p)">Volver a la de fábrica</button>
          </div>
        </section>
      } @empty {
        <p class="ayuda">Cargando…</p>
      }

      <section class="tarjeta">
        <h2>Cómo editarla</h2>
        <ol class="pasos-ayuda">
          <li>Descarga la plantilla y ábrela en Word.</li>
          <li>Cambia lo que necesites: encabezado, logo, pie de página, márgenes o fuente.</li>
          <li>Deja <span class="mono">{{ '\${CUERPO}' }}</span> solo en su propio párrafo: ahí va el acta.</li>
          <li>Guarda como .docx y súbela. Las actas ya validadas no cambian: conservan su Word.</li>
        </ol>
        <table class="marcadores">
          <thead><tr><th>Marcador</th><th>Se reemplaza por</th></tr></thead>
          <tbody>
            @for (m of marcadores(); track m.marcador) {
              <tr><td class="mono">{{ m.marcador }}</td><td>{{ m.descripcion }}</td></tr>
            }
          </tbody>
        </table>
      </section>
    </div>
  `,
})
export class PlantillaPagina {
  private readonly api = inject(PlantillaApi);
  private readonly aviso = inject(AvisoService);

  protected readonly plantillas = signal<Plantilla[]>([]);
  protected readonly marcadores = signal<Marcador[]>([]);
  protected readonly ocupado = signal(false);
  protected readonly fechaCorta = fechaCorta;
  protected readonly hora = hora;

  constructor() {
    void this.cargar();
    this.api.marcadores().subscribe({ next: m => this.marcadores.set(m), error: () => undefined });
  }

  protected async descargar(p: Plantilla): Promise<void> {
    await this.accion(async () => {
      guardarArchivo(await firstValueFrom(this.api.descargar(p.salaId)), 'plantilla-acta.docx');
      await this.cargar();
    });
  }

  protected async subir(p: Plantilla, input: HTMLInputElement): Promise<void> {
    const archivo = input.files?.[0];
    input.value = '';
    if (!archivo) return;
    await this.accion(async () => {
      const r = await firstValueFrom(this.api.subir(p.salaId, archivo));
      this.aviso.ok(`Plantilla actualizada: versión ${r.numeroVersion}.`);
      await this.cargar();
    });
  }

  protected async restaurar(p: Plantilla): Promise<void> {
    if (!confirm('¿Volver a la plantilla de fábrica? La actual queda guardada como versión anterior.')) return;
    await this.accion(async () => {
      const r = await firstValueFrom(this.api.restaurar(p.salaId));
      this.aviso.ok(`Plantilla de fábrica restaurada: versión ${r.numeroVersion}.`);
      await this.cargar();
    });
  }

  private async cargar(): Promise<void> {
    try {
      this.plantillas.set(await firstValueFrom(this.api.listar()));
    } catch {
      // El aviso muestra el motivo
    }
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
