import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { UserService, Profile } from '../../../core/services/user.service';
import { MediaService } from '../../../core/services/media.service';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [ReactiveFormsModule, CommonModule],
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

  constructor(
    private fb: FormBuilder,
    private userService: UserService,
    private mediaService: MediaService
  ) {
    this.profileForm = this.fb.group({
      username: ['', [Validators.minLength(3), Validators.maxLength(50)]],
      email: ['', [Validators.email]]
    });
  }

  ngOnInit(): void {
    this.loadProfile();
  }

  loadProfile(): void {
    this.loading = true;
    this.userService.getMyProfile().subscribe({
      next: (profile) => {
        this.profile = profile;
        this.profileForm.patchValue({
          username: profile.username,
          email: profile.email
        });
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

    // Validation côté client (5 Mo max)
    if (file.size > 5 * 1024 * 1024) {
      this.errorMessage = 'Fichier trop volumineux (max 5 Mo).';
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
            this.uploading = false;
            this.successMessage = 'Avatar mis à jour !';
            setTimeout(() => this.successMessage = null, 3000);
          },
          error: () => {
            this.uploading = false;
            this.errorMessage = 'Erreur lors de la mise à jour du profil.';
          }
        });
      },
      error: () => {
        this.uploading = false;
        this.errorMessage = 'Erreur lors de l\'upload de l\'image.';
      }
    });
  }
}