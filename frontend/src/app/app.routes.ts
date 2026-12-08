import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./features/disponibilidad/disponibilidad.component').then(
        (m) => m.DisponibilidadComponent,
      ),
  },
];
