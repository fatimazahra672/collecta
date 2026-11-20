import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface MediaResponse {
  id: string;
  ownerId: string;
  objectKey: string;
  contentType: string;
  size: number;
  thumbnailSmallUrl: string | null;
  thumbnailLargeUrl: string | null;
  createdAt: string;
}

export interface PublicMediaResponse {
  id: string;
  objectKey: string;
  contentType: string;
  size: number;
  thumbnailSmallUrl: string | null;
  thumbnailLargeUrl: string | null;
}

@Injectable({
  providedIn: 'root'
})
export class MediaService {
  private readonly API_URL = 'http://localhost:8085/api/v1/media';

  constructor(private http: HttpClient) {}

  upload(file: File): Observable<MediaResponse> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<MediaResponse>(`${this.API_URL}/upload`, formData);
  }

  getMediaById(id: string): Observable<MediaResponse> {
    return this.http.get<MediaResponse>(`${this.API_URL}/${encodeURIComponent(id)}`);
  }

  getPublicMediaById(id: string): Observable<PublicMediaResponse> {
    return this.http.get<PublicMediaResponse>(
      `http://localhost:8085/api/v1/public/media/${encodeURIComponent(id)}`
    );
  }
}