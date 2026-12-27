import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { tc } from '../../shared/formato';

/** Reproductor de la audiencia. El audio se pide por rangos: se puede saltar a cualquier minuto. */
@Injectable()
export class Reproductor {
  private readonly audio = new Audio();
  readonly t = signal(0);
  readonly sonando = signal(false);
  readonly duracion = signal(0);
  readonly velocidad = signal(1);
  readonly seguir = signal(true);
  readonly limpia = signal(false);
  readonly fuente = signal<string | null>(null);
  readonly error = signal<string | null>(null);
  readonly reloj = computed(() => `${tc(this.t())} / ${tc(this.duracion())}`);

  private hasta: number | null = null;
  private cuadro = 0;
  private ctx?: AudioContext;
  private nodos?: { fuente: MediaElementAudioSourceNode; entrada: AudioNode; salida: AudioNode };

  constructor() {
    this.audio.preload = 'metadata';
    this.audio.addEventListener('loadedmetadata', () => {
      if (Number.isFinite(this.audio.duration)) this.duracion.set(this.audio.duration);
    });
    this.audio.addEventListener('error', () => {
      if (this.audio.getAttribute('src')) this.error.set('No se pudo cargar el audio de la audiencia.');
      this.sonando.set(false);
    });
    this.audio.addEventListener('ended', () => this.pausar());
    inject(DestroyRef).onDestroy(() => {
      cancelAnimationFrame(this.cuadro);
      this.audio.pause();
      this.audio.removeAttribute('src');
      this.audio.load();
      void this.ctx?.close();
    });
  }

  cargar(url: string | null, duracionEstimada: number | null): void {
    if (duracionEstimada && !this.duracion()) this.duracion.set(duracionEstimada);
    if (url === this.fuente()) return;
    this.fuente.set(url);
    this.error.set(null);
    if (url) this.audio.src = url;
    else this.audio.removeAttribute('src');
  }

  /** Salta a un segundo; con hasta, se detiene ahí (para escuchar una muestra). */
  ir(segundos: number, tocar = false, hasta?: number): void {
    const max = this.duracion() || Number.MAX_SAFE_INTEGER;
    const t = Math.max(0, Math.min(max, segundos));
    this.t.set(t);
    this.hasta = hasta ?? null;
    if (this.fuente()) this.audio.currentTime = t;
    if (tocar) void this.tocar();
  }

  async tocar(): Promise<void> {
    if (!this.fuente()) {
      this.error.set('Esta audiencia aún no tiene audio.');
      return;
    }
    this.audio.playbackRate = this.velocidad();
    try {
      await this.audio.play();
      this.sonando.set(true);
      cancelAnimationFrame(this.cuadro);
      this.cuadro = requestAnimationFrame(this.bucle);
    } catch {
      this.sonando.set(false);
      this.error.set('El navegador no pudo reproducir el audio.');
    }
  }

  pausar(): void {
    this.audio.pause();
    this.sonando.set(false);
    cancelAnimationFrame(this.cuadro);
  }

  alternar(): void {
    if (this.sonando()) this.pausar();
    else void this.tocar();
  }

  mover(segundos: number): void {
    this.ir(this.t() + segundos);
  }

  fijarVelocidad(v: number): void {
    this.velocidad.set(v);
    this.audio.playbackRate = v;
  }

  /** Filtro de voz: corta graves y agudos y comprime, para audios con ruido de sala o de Meet. */
  escuchaLimpia(activa: boolean): void {
    this.limpia.set(activa);
    if (!this.ctx) {
      if (!activa) return;
      this.ctx = new AudioContext();
      const fuente = this.ctx.createMediaElementSource(this.audio);
      const graves = this.ctx.createBiquadFilter();
      graves.type = 'highpass';
      graves.frequency.value = 120;
      const agudos = this.ctx.createBiquadFilter();
      agudos.type = 'lowpass';
      agudos.frequency.value = 7000;
      const compresor = this.ctx.createDynamicsCompressor();
      compresor.threshold.value = -32;
      compresor.ratio.value = 4;
      graves.connect(agudos);
      agudos.connect(compresor);
      this.nodos = { fuente, entrada: graves, salida: compresor };
    }
    const n = this.nodos!;
    n.fuente.disconnect();
    n.salida.disconnect();
    if (activa) {
      n.fuente.connect(n.entrada);
      n.salida.connect(this.ctx.destination);
    } else {
      n.fuente.connect(this.ctx.destination);
    }
    void this.ctx.resume();
  }

  private readonly bucle = (): void => {
    if (!this.sonando()) return;
    const t = this.audio.currentTime;
    this.t.set(t);
    if (this.hasta != null && t >= this.hasta) {
      this.hasta = null;
      this.pausar();
      return;
    }
    this.cuadro = requestAnimationFrame(this.bucle);
  };
}
