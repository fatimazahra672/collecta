import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Collection {
  id: string;
  name: string;
  description: string | null;
  type: string;
  isPublic: boolean;
  shareToken: string | null;
  coverItemId: string | null;
  coverMediaId: string | null;
  itemCount?: number | null;
  coverUrl?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateCollectionRequest {
  name: string;
  description: string | null;
  type: string;
  coverMediaId?: string;
}

export interface UpdateCollectionRequest {
  name?: string;
  description?: string | null;
  type?: string;
  coverItemId?: string;
  coverMediaId?: string;
}

export interface PublicCollection {
  id: string;
  name: string;
  description: string | null;
  type: string;
  coverItemId: string | null;
  coverMediaId: string | null;
  coverUrl?: string | null;
}

export interface ShareResponse {
  shareToken: string;
  publicPath: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

@Injectable({
  providedIn: 'root'
})
export class CollectionService {
  private readonly API_ROOT = 'http://localhost:8085/api/v1';
  private readonly API_URL = `${this.API_ROOT}/collections`;

  constructor(private http: HttpClient) {}

  getMyCollections(q = '', size = 20, page = 0): Observable<PageResponse<Collection>> {
    let params = new HttpParams()
      .set('size', size)
      .set('page', page);
    if (q.trim()) {
      params = params.set('q', q.trim());
    }
    return this.http.get<PageResponse<Collection>>(this.API_URL, { params });
  }

  createCollection(request: CreateCollectionRequest): Observable<Collection> {
    return this.http.post<Collection>(this.API_URL, request);
  }

  getCollection(id: string): Observable<Collection> {
    return this.http.get<Collection>(`${this.API_URL}/${encodeURIComponent(id)}`);
  }

  updateCollection(id: string, request: CreateCollectionRequest): Observable<Collection> {
    return this.http.put<Collection>(`${this.API_URL}/${encodeURIComponent(id)}`, request);
  }

  updateCollectionFields(id: string, request: UpdateCollectionRequest): Observable<Collection> {
    return this.http.patch<Collection>(`${this.API_URL}/${encodeURIComponent(id)}`, request);
  }

  deleteCollection(id: string): Observable<void> {
    return this.http.delete<void>(`${this.API_URL}/${encodeURIComponent(id)}`);
  }

  getPublicCollection(token: string): Observable<PublicCollection> {
    return this.http.get<PublicCollection>(
      `${this.API_ROOT}/public/collections/${encodeURIComponent(token)}`
    );
  }

  createShareLink(collectionId: string): Observable<ShareResponse> {
    return this.http.post<ShareResponse>(
      `${this.API_URL}/${encodeURIComponent(collectionId)}/share`,
      {}
    );
  }

  revokeShareLink(collectionId: string): Observable<void> {
    return this.http.delete<void>(`${this.API_URL}/${encodeURIComponent(collectionId)}/share`);
  }

  getPublicUrl(publicPath: string): string {
    const token = publicPath.split('/').filter(Boolean).pop();
    return token ? `${window.location.origin}/shared/${encodeURIComponent(token)}` : '';
  }
}