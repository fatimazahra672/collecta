import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { BaseChartDirective } from 'ng2-charts';
import { ChartData, ChartOptions } from 'chart.js';
import { forkJoin, of } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';
import { StatsService, OverviewStats } from '../../core/services/stats.service';

interface TagUsage {
  name: string;
  itemCount: number;
}

@Component({
  selector: 'app-stats',
  standalone: true,
  imports: [CommonModule, BaseChartDirective],
  templateUrl: './stats.component.html',
  styleUrls: ['./stats.component.css']
})
export class StatsComponent implements OnInit {
  private readonly apiUrl = 'http://localhost:8085/api/v1';
  private readonly colors = ['#6366f1', '#ec4899', '#10b981', '#f59e0b', '#8b5cf6', '#06b6d4'];

  // Libellés lisibles pour les types de collection
  private readonly typeLabels: Record<string, string> = {
    LIVRE: 'Livres',
    FILM: 'Films',
    JEU: 'Jeux',
    JEU_VIDEO: 'Jeux vidéo',
    MUSIQUE: 'Musique',
    OBJET: 'Objets'
  };

  stats: OverviewStats | null = null;
  loading = true;
  error: string | null = null;
  hasTypeData = false;
  tagUsage: TagUsage[] = [];
  tagCloudLoading = true;
  tagCloudError: string | null = null;
  tagCloudExpanded = false;

  // --- Données des graphiques ---
  public pieChartData: ChartData<'doughnut'> = { labels: [], datasets: [{ data: [], backgroundColor: [] }] };
  public barChartData: ChartData<'bar'> = {
    labels: [],
    datasets: [{ label: 'Éléments', data: [], backgroundColor: '#6366f1' }]
  };
  public lineChartData: ChartData<'line'> = {
    labels: [],
    datasets: [{ label: 'Éléments ajoutés', data: [], borderColor: '#6366f1', backgroundColor: '#6366f1', fill: false }]
  };

  // --- Options : une seule série, donc pas de légende ; axes à partir de 0, nombres entiers ---
  public pieChartOptions: ChartOptions<'doughnut'> = {
    responsive: true,
    plugins: { legend: { position: 'bottom' } }
  };
  public barChartOptions: ChartOptions<'bar'> = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: { legend: { display: false } },
    scales: { y: { beginAtZero: true, ticks: { precision: 0 } } }
  };
  public lineChartOptions: ChartOptions<'line'> = {
    responsive: true,
    plugins: { legend: { display: false } },
    scales: { y: { beginAtZero: true, ticks: { precision: 0 } } }
  };

  constructor(private statsService: StatsService, private http: HttpClient) {}

  ngOnInit(): void {
    const token = localStorage.getItem('accessToken');
    const headers = { Authorization: 'Bearer ' + token };

    // 1. KPI
    this.statsService.getOverview().subscribe({
      next: (data) => { this.stats = data; this.loading = false; },
      error: () => { this.error = 'Impossible de charger les statistiques.'; this.loading = false; }
    });

    // 2. Notes et ajouts dans le temps
    this.http.get<any>(`${this.apiUrl}/stats/details`, { headers }).subscribe({
      next: (details) => {
        if (details.byRating) {
          const keys = Object.keys(details.byRating).sort((a, b) => parseInt(a, 10) - parseInt(b, 10));
          this.barChartData = {
            labels: keys.map(k => k + '★'),
            datasets: [{ label: 'Éléments', data: keys.map(k => details.byRating[k]), backgroundColor: '#6366f1' }]
          };
        }
        if (details.byMonth) {
          const keys = Object.keys(details.byMonth).sort();
          this.lineChartData = {
            labels: keys.map(k => k.substring(0, 7)), // AAAA-MM
            datasets: [{
              label: 'Éléments ajoutés',
              data: keys.map(k => details.byMonth[k]),
              borderColor: '#6366f1',
              backgroundColor: '#6366f1',
              fill: false,
              tension: 0.3
            }]
          };
        }
      }
    });

    // 3. Répartition par type : type de chaque collection × nombre d'éléments
    this.loadTypeDistribution(headers);

    // 4. Tags réellement associés aux éléments de l'utilisateur
    this.http.get<TagUsage[]>(`${this.apiUrl}/items/stats/by-tag`, { headers }).subscribe({
      next: (tags) => {
        this.tagUsage = tags;
        this.tagCloudLoading = false;
      },
      error: (error: unknown) => {
        console.error(error);
        this.tagCloudError = 'Impossible de charger les tags.';
        this.tagCloudLoading = false;
      }
    });
  }

  tagSize(itemCount: number): string {
    const largestCount = this.tagUsage[0]?.itemCount ?? 1;
    const ratio = itemCount / largestCount;
    if (ratio >= 0.75) return 'text-base font-semibold';
    if (ratio >= 0.4) return 'text-sm font-medium';
    return 'text-xs';
  }

  get visibleTagUsage(): TagUsage[] {
    return this.tagCloudExpanded ? this.tagUsage : this.tagUsage.slice(0, 6);
  }

  private loadTypeDistribution(headers: Record<string, string>): void {
    this.http.get<any>(`${this.apiUrl}/collections?size=100`, { headers }).pipe(
      switchMap((res) => {
        const collections: any[] = Array.isArray(res) ? res : (res?.content ?? res?.items ?? []);
        if (collections.length === 0) {
          return of({ collections, counts: [] as any[] });
        }
        const ids = collections.map(c => c.id).join(',');
        return this.http.get<any[]>(`${this.apiUrl}/items/counts?collectionIds=${ids}`, { headers }).pipe(
          catchError(() => of([] as any[])),
          switchMap(counts => of({ collections, counts }))
        );
      }),
      catchError(() => of({ collections: [] as any[], counts: [] as any[] }))
    ).subscribe(({ collections, counts }) => {
      // Nombre d'éléments par collection
      const countById = new Map<string, number>();
      for (const c of counts) {
        countById.set(c.collectionId, Number(c.count ?? c.itemCount ?? c.total ?? 0));
      }

      // Somme par type de collection
      const byType = new Map<string, number>();
      for (const col of collections) {
        const label = this.typeLabel(col.type);
        byType.set(label, (byType.get(label) ?? 0) + (countById.get(col.id) ?? 0));
      }

      const entries = [...byType.entries()].filter(([, n]) => n > 0).sort((a, b) => b[1] - a[1]);
      this.hasTypeData = entries.length > 0;
      this.pieChartData = {
        labels: entries.map(([label]) => label),
        datasets: [{
          data: entries.map(([, n]) => n),
          backgroundColor: entries.map((_, i) => this.colors[i % this.colors.length])
        }]
      };
    });
  }

  private typeLabel(type: string | null | undefined): string {
    if (!type) return 'Autres';
    return this.typeLabels[type.toUpperCase()] ?? type.charAt(0).toUpperCase() + type.slice(1).toLowerCase();
  }
}