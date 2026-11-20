import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Tag {
  id: string;
  name: string;
}

@Injectable({ providedIn: 'root' })
export class TagService {
  private readonly API_URL = 'http://localhost:8085/api/v1/tags';

  constructor(private http: HttpClient) {}

  getTags(): Observable<Tag[]> {
    return this.http.get<Tag[]>(this.API_URL);
  }

  createTag(name: string): Observable<Tag> {
    return this.http.post<Tag>(this.API_URL, { name });
  }

  deleteTag(id: string): Observable<void> {
    return this.http.delete<void>(`${this.API_URL}/${encodeURIComponent(id)}`);
  }
}
