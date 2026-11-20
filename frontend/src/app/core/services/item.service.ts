import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, of } from 'rxjs';

export interface ItemSearchFilters {
  q?: string;
  tag?: string;
  page?: number;
  size?: number;
}

export interface Item {
  id: string;
  collectionId: string;
  title: string;
  subtitle: string | null;
  creator: string | null;
  coverMediaId: string | null;
  coverUrl?: string | null;
  rating: number | null;
  status: string | null;
  notes: string | null;
  metadata: Record<string, unknown> | null;
  tags: string[];
  createdAt: string;
  updatedAt: string;
}

export interface CreateItemRequest {
  title: string;
  subtitle: string | null;
  creator: string | null;
  coverMediaId: string | null;
  rating: number | null;
  status: string | null;
  notes: string | null;
  metadata: Record<string, unknown>;
  tags: string[];
}

export interface UpdateItemRequest {
  coverMediaId: string;
}

export interface CollectionItemCount {
  collectionId: string;
  itemCount: number;
}

export interface PublicItem {
  id: string;
  title: string;
  subtitle: string | null;
  creator: string | null;
  coverMediaId: string | null;
  rating: number | null;
  metadata: Record<string, unknown>;
  tags: string[];
  coverUrl?: string | null;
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
export class ItemService {
  private readonly API_ROOT = 'http://localhost:8085/api/v1';
  private readonly COLLECTIONS_URL = `${this.API_ROOT}/collections`;

  constructor(private http: HttpClient) {}

  getItemsByCollection(
    collectionId: string,
    filters: ItemSearchFilters = {}
  ): Observable<PageResponse<Item>> {
    let params = new HttpParams();
    if (filters.q?.trim()) {
      params = params.set('q', filters.q.trim());
    }
    if (filters.tag?.trim()) {
      params = params.set('tag', filters.tag.trim());
    }
    if (filters.page !== undefined) {
      params = params.set('page', filters.page);
    }
    if (filters.size !== undefined) {
      params = params.set('size', filters.size);
    }

    return this.http.get<PageResponse<Item>>(
      `${this.COLLECTIONS_URL}/${encodeURIComponent(collectionId)}/items`,
      { params }
    );
  }

  getCollectionCounts(collectionIds: string[]): Observable<CollectionItemCount[]> {
    if (collectionIds.length === 0) {
      return of([]);
    }
    const params = new HttpParams().set('collectionIds', collectionIds.join(','));
    return this.http.get<CollectionItemCount[]>(`${this.API_ROOT}/items/counts`, { params });
  }

  createItem(collectionId: string, request: CreateItemRequest): Observable<Item> {
    return this.http.post<Item>(
      `${this.COLLECTIONS_URL}/${encodeURIComponent(collectionId)}/items`,
      request
    );
  }

  getItemById(id: string): Observable<Item> {
    return this.http.get<Item>(`${this.API_ROOT}/items/${encodeURIComponent(id)}`);
  }

  updateItem(id: string, request: UpdateItemRequest): Observable<Item> {
    return this.http.patch<Item>(`${this.API_ROOT}/items/${encodeURIComponent(id)}`, request);
  }

  replaceItem(id: string, request: CreateItemRequest): Observable<Item> {
    return this.http.put<Item>(`${this.API_ROOT}/items/${encodeURIComponent(id)}`, request);
  }

  deleteItem(id: string): Observable<void> {
    return this.http.delete<void>(`${this.API_ROOT}/items/${encodeURIComponent(id)}`);
  }

  deleteCollectionItems(collectionId: string): Observable<void> {
    return this.http.delete<void>(
      `${this.COLLECTIONS_URL}/${encodeURIComponent(collectionId)}/items`
    );
  }

  getPublicItems(token: string, page = 0, size = 20): Observable<PageResponse<PublicItem>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<PublicItem>>(
      `${this.API_ROOT}/public/collections/${encodeURIComponent(token)}/items`,
      { params }
    );
  }
}