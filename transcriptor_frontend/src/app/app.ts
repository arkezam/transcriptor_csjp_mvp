import { Component, ElementRef, computed, inject, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AudienciaActual } from './core/audiencia-actual';
import { AvisoService } from './core/aviso';
import { UsuarioService } from './core/usuario';

interface Paso {
  vista: string;
  titulo: string;
  ruta: string | null;
}

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  template: `
    <header class="top">
      <a class="marca" routerLink="/"><b>SIRA</b><span>Actas de vista de la causa<br>Sala Laboral de Puno</span></a>
      <nav class="pasos" aria-label="Pasos">
        @for (p of pasos(); track p.vista; let k = $index) {
          @if (p.ruta) {
            <a [routerLink]="p.ruta" [attr.aria-current]="vista() === p.vista ? 'page' : null"><i>{{ k + 1 }}</i>{{ p.titulo }}</a>
          } @else {
            <span aria-disabled="true"><i>{{ k + 1 }}</i>{{ p.titulo }}</span>
          }
        }
      </nav>
      <a class="b lig" routerLink="/glosario" title="Términos que la transcripción escribe mal">Glosario</a>
      <a class="b lig" routerLink="/plantilla" title="Plantilla Word del acta">Plantilla</a>
      <button class="b" type="button" (click)="abrirUsuario()" title="Nombre para el registro de auditoría">
        {{ usuario.nombre() || 'Indicar usuario' }}
      </button>
    </header>

    <main class="main"><router-outlet /></main>

    <dialog #dlgUsuario (close)="0">
      <form method="dialog" (submit)="guardarUsuario(nombre.value)">
        <h2>¿Quién usa el portal?</h2>
        <p class="ayuda">Tu nombre queda en el registro de cada cambio. Es provisional, hasta que haya inicio de sesión.</p>
        <label class="blo">Nombre<input #nombre [value]="usuario.nombre()" maxlength="100" autofocus></label>
        <div class="bot fin">
          <button class="b" type="button" (click)="dlgUsuario.close()">Cancelar</button>
          <button class="b pri" type="submit">Guardar</button>
        </div>
      </form>
    </dialog>

    @if (aviso.actual(); as a) {
      <div class="aviso" [class.mal]="a.mal" role="status" aria-live="polite">{{ a.texto }}</div>
    }
  `,
})
export class App {
  protected readonly usuario = inject(UsuarioService);
  protected readonly aviso = inject(AvisoService);
  private readonly actual = inject(AudienciaActual);
  private readonly router = inject(Router);
  private readonly dialogo = viewChild.required<ElementRef<HTMLDialogElement>>('dlgUsuario');

  private readonly url = toSignal(
    this.router.events.pipe(filter(e => e instanceof NavigationEnd), map(e => e.urlAfterRedirects)),
    { initialValue: this.router.url },
  );

  protected readonly vista = computed(() => {
    const u = this.url().split('?')[0];
    if (u.endsWith('/revision')) return 'revision';
    if (u.endsWith('/acta')) return 'acta';
    if (u.startsWith('/audiencias/')) return 'expediente';
    return 'bandeja';
  });

  protected readonly pasos = computed<Paso[]>(() => {
    const id = this.vista() === 'bandeja' ? null : this.actual.id();
    const hay = id != null && this.actual.conTranscripcion();
    const nueva = this.url().startsWith('/audiencias/nueva');
    return [
      { vista: 'bandeja', titulo: 'Bandeja', ruta: '/' },
      { vista: 'expediente', titulo: 'Expediente', ruta: nueva ? '/audiencias/nueva' : id != null ? `/audiencias/${id}/expediente` : null },
      { vista: 'revision', titulo: 'Revisión', ruta: hay && !nueva ? `/audiencias/${id}/revision` : null },
      { vista: 'acta', titulo: 'Acta', ruta: hay && !nueva ? `/audiencias/${id}/acta` : null },
    ];
  });

  constructor() {
    if (!this.usuario.nombre()) {
      queueMicrotask(() => this.abrirUsuario());
    }
  }

  protected abrirUsuario(): void {
    this.dialogo().nativeElement.showModal();
  }

  protected guardarUsuario(nombre: string): void {
    this.usuario.fijar(nombre);
    if (nombre.trim()) this.aviso.ok('Listo. Tus cambios quedarán registrados a tu nombre.');
  }
}
