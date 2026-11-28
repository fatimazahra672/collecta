import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface OverviewStats {
  totalItems: number;
  totalCollections: number;
  averageRating: number;
  last30DaysAdded: number;
}

@Injectable({
  providedIn: 'root'
})
export class StatsService {
  private readonly API_ROOT = 'http://localhost:8085/api/v1';
  private readonly STATS_URL = `${this.API_ROOT}/stats`;

  constructor(private http: HttpClient) {}

  getOverview(): Observable<OverviewStats> {
    return this.http.get<OverviewStats>(`${this.STATS_URL}/overview`);
  }
}