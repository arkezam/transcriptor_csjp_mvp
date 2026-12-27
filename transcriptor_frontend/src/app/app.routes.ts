import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', title: 'Bandeja · SIRA', loadComponent: () => import('./features/bandeja/bandeja').then(m => m.BandejaPagina) },
  { path: 'audiencias/nueva', title: 'Nueva audiencia · SIRA', loadComponent: () => import('./features/expediente/expediente').then(m => m.ExpedientePagina) },
  { path: 'audiencias/:id/expediente', title: 'Expediente · SIRA', loadComponent: () => import('./features/expediente/expediente').then(m => m.ExpedientePagina) },
  { path: 'audiencias/:id/revision', title: 'Revisión · SIRA', loadComponent: () => import('./features/revision/revision').then(m => m.RevisionPagina) },
  { path: 'audiencias/:id/acta', title: 'Acta · SIRA', loadComponent: () => import('./features/acta/acta').then(m => m.ActaPagina) },
  { path: 'plantilla', title: 'Plantilla del acta · SIRA', loadComponent: () => import('./features/plantilla/plantilla').then(m => m.PlantillaPagina) },
  { path: 'glosario', title: 'Glosario · SIRA', loadComponent: () => import('./features/glosario/glosario').then(m => m.GlosarioPagina) },
  { path: '**', redirectTo: '' },
];
