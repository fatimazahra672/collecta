import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Profile {
  id: string;
  username: string;
  email: string;
  avatarMediaId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface UpdateProfileRequest {
  username?: string;
  email?: string;
}

@Injectable({
  providedIn: 'root'
})
export class UserService {
  private readonly API_URL = 'http://localhost:8085/api/v1/users';

  constructor(private http: HttpClient) {}

  getMyProfile(): Observable<Profile> {
    return this.http.get<Profile>(`${this.API_URL}/me`);
  }

  updateMyProfile(request: UpdateProfileRequest): Observable<Profile> {
    return this.http.patch<Profile>(`${this.API_URL}/me`, request);
  }

  deleteMyProfile(): Observable<void> {
    return this.http.delete<void>(`${this.API_URL}/me`);
  }

  updateAvatar(mediaId: string): Observable<Profile> {
    return this.http.patch<Profile>(`${this.API_URL}/me/avatar`, { mediaId });
  }

  createProfile(request: { userId: string; email: string; username: string }): Observable<Profile> {
    return this.http.post<Profile>(this.API_URL, request);
  }
}