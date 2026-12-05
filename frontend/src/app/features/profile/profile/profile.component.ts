import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of, switchMap } from 'rxjs';
import { UserService, Profile } from '../../../core/services/user.service';
import { MediaService } from '../../../core/services/media.service';
import { Collection, CollectionService } from '../../../core/services/collection.service';
import { ItemService } from '../../../core/services/item.service';
import { collectionTypeLabel } from '../../../shared/item-options';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [ReactiveFormsModule, CommonModule, RouterLink],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.css'
})
export class ProfileComponent implements OnInit {
  profile: Profile | null = null;
  profileForm: FormGroup;
  loading = true;
  saving = false;
  uploading = false;
  errorMessage: string | null = null;
  successMessage: string | null = null;
  avatarUrl: string | null = null;
  collections: Collection[] = [];
  collectionCount = 0;
  itemCount = 0;
  statsErrorMessage: string | null = null;
  readonly typeLabel = collectionTypeLabel;

  constructor(
    private fb: FormBuilder,
    private userService: UserService,
    private mediaService: MediaService,
    private collectionService: CollectionService,
    private itemService: ItemService
  ) {
    this.profileForm = this.fb.group({
      username: ['', [Validators.minLength(3), Validators.maxLength(50)]],
      email: ['', [Validators.email]]
    });
  }

  get username() {
    return this.profileForm.get('username');
  }

  get email() {
    return this.profileForm.get('email');
  }

  get initial(): string {
    return (this.profile?.username?.charAt(0) || '?').toUpperCase();
  }

  ngOnInit(): void {
    this.loadProfile();
  }

  loadProfile(): void {
    this.loading = true;
    this.userService.getMyProfile().subscribe({
      next: (profile) => {
        this.profile = profile;
        this.profileForm.reset({
          username: profile.username,
          email: profile.email
        });
        if (profile.avatarMediaId) {
          this.loadAvatar(profile.avatarMediaId);
        }
        this.loadLibrarySummary();
        this.loading = false;
      },
      error: (err) => {
        this.loading = false;
        if (err.status === 404) {
          this.errorMessage = 'Profil non trouvé. Veuillez le créer.';
        } else {
          this.errorMessage = 'Erreur lors du chargement du profil.';
        }
      }
    });
  }

  private loadAvatar(mediaId: string): void {
    this.mediaService.getMediaById(mediaId).subscribe({
      next: (media) => this.avatarUrl = media.thumbnailLargeUrl || media.objectKey,
      error: (error: unknown) => {
        this.avatarUrl = null;
        console.error(error);
      }
    });
  }

  private loadLibrarySummary(): void {
    this.statsErrorMessage = null;
    this.collectionService.getMyCollections('', 100).subscribe({
      next: (page) => {
        const recentCollections = page.content.slice(0, 5);
        this.collections = recentCollections;
        this.collectionCount = page.totalElements;
        const ids = page.content.map((collection) => collection.id);
        this.itemService.getCollectionCounts(ids).subscribe({
          next: (counts) => this.itemCount = counts.reduce((total, entry) => total + entry.itemCount, 0),
          error: (error: unknown) => {
            this.statsErrorMessage = 'Les statistiques de la bibliothèque sont indisponibles.';
            console.error(error);
          }
        });
        if (recentCollections.length) {
          forkJoin(recentCollections.map((collection) => this.loadCollectionCover(collection))).subscribe({
            next: (collections) => this.collections = collections,
            error: (error: unknown) => {
              console.error(error);
            }
          });
        }
      },
      error: (error: unknown) => {
        this.statsErrorMessage = 'Les statistiques de la bibliothèque sont indisponibles.';
        console.error(error);
      }
    });
  }

  private loadCollectionCover(collection: Collection): Observable<Collection> {
    if (collection.coverMediaId) {
      return this.loadCoverMedia(collection, collection.coverMediaId);
    }
    if (!collection.coverItemId) {
      return of(collection);
    }

    return this.itemService.getItemById(collection.coverItemId).pipe(
      switchMap((item) => item.coverMediaId
        ? this.loadCoverMedia(collection, item.coverMediaId)
        : of(collection)),
      catchError((error: unknown) => {
        console.error(error);
        return of(collection);
      })
    );
  }

  private loadCoverMedia(collection: Collection, mediaId: string): Observable<Collection> {
    return this.mediaService.getMediaById(mediaId).pipe(
      map((media) => ({
        ...collection,
        coverUrl: media.thumbnailLargeUrl || media.objectKey
      })),
      catchError((error: unknown) => {
        console.error(error);
        return of(collection);
      })
    );
  }

  resetForm(): void {
    if (!this.profile) return;
    this.profileForm.reset({
      username: this.profile.username,
      email: this.profile.email
    });
    this.errorMessage = null;
  }

  onSave(): void {
    if (this.profileForm.invalid) {
      this.profileForm.markAllAsTouched();
      return;
    }

    this.saving = true;
    this.errorMessage = null;
    this.successMessage = null;

    this.userService.updateMyProfile(this.profileForm.value).subscribe({
      next: (updated) => {
        this.profile = updated;
        this.profileForm.reset({
          username: updated.username,
          email: updated.email
        });
        this.saving = false;
        this.successMessage = 'Profil mis à jour avec succès !';
        setTimeout(() => this.successMessage = null, 3000);
      },
      error: () => {
        this.saving = false;
        this.errorMessage = 'Erreur lors de la mise à jour.';
      }
    });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (!input.files || input.files.length === 0) return;

    const file = input.files[0];

    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)
        || file.size === 0 || file.size > 5 * 1024 * 1024) {
      this.errorMessage = 'Choisissez une image JPEG, PNG ou WebP de 5 Mo maximum.';
      input.value = '';
      return;
    }

    this.uploading = true;
    this.errorMessage = null;

    // 1. Upload du fichier vers media-service
    this.mediaService.upload(file).subscribe({
      next: (media) => {
        // 2. Mise à jour du profil avec l'ID du média
        this.userService.updateAvatar(media.id).subscribe({
          next: (profile) => {
            this.profile = profile;
            this.loadAvatar(media.id);
            this.uploading = false;
            input.value = '';
            this.successMessage = 'Avatar mis à jour !';
            setTimeout(() => this.successMessage = null, 3000);
          },
          error: () => {
            this.uploading = false;
            input.value = '';
            this.errorMessage = 'Erreur lors de la mise à jour du profil.';
          }
        });
      },
      error: () => {
        this.uploading = false;
        input.value = '';
        this.errorMessage = 'Erreur lors de l\'upload de l\'image.';
      }
    });
  }
}