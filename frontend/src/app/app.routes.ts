import { Routes } from '@angular/router';
import { AuthGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: 'shared/:token',
    loadComponent: () => import('./features/public-collection/public-collection.component')
      .then(m => m.PublicCollectionComponent)
  },
  {
    path: 'login',
    loadComponent: () => import('./features/auth/login/login.component').then(m => m.LoginComponent)
  },
  {
    path: 'register',
    loadComponent: () => import('./features/auth/register/register.component').then(m => m.RegisterComponent)
  },
  {
    path: '',
    canActivate: [AuthGuard],
    loadComponent: () => import('./shared/components/shell/shell.component').then(m => m.ShellComponent),
    children: [
      {
        path: '',
        redirectTo: 'collections',
        pathMatch: 'full'
      },
      {
        path: 'collections',
        loadComponent: () => import('./features/collections/collection-list/collection-list.component').then(m => m.CollectionListComponent)
      },
      {
        path: 'collections/:id',
        loadComponent: () => import('./features/collection-detail/collection-detail.component').then(m => m.CollectionDetailComponent)
      },
      {
        path: 'profile',
        loadComponent: () => import('./features/profile/profile/profile.component').then(m => m.ProfileComponent)
      },
      {
        path: 'stats',
        loadComponent: () => import('./features/stats/stats.component').then(m => m.StatsComponent)
      },
      {
        path: 'import',
        loadComponent: () => import('./features/import/import.component').then(m => m.ImportComponent)
      }
    ]
  },
  {
    path: '**',
    redirectTo: '/login'
  }
];