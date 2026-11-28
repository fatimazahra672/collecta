import { CommonModule } from '@angular/common';
import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Item, ItemService } from '../../../core/services/item.service';
import { MediaService } from '../../../core/services/media.service';
import { map, switchMap } from 'rxjs';
import { StarRatingComponent } from '../../../shared/components/star-rating/star-rating.component';
import { statusOptionsFor, statusPillClass } from '../../../shared/item-options';

@Component({
  selector: 'app-item-detail',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, StarRatingComponent],
  templateUrl: './item-detail.component.html'
})
export class ItemDetailComponent implements OnInit {
  @Input({ required: true }) itemId!: string;
  @Output() close = new EventEmitter<void>();
  @Output() coverSelected = new EventEmitter<string>();

  item: Item | null = null;
  editForm: FormGroup;
  loading = true;
  errorMessage: string | null = null;
  editErrorMessage: string | null = null;
  editing = false;
  saving = false;
  deleting = false;
  coverUploading = false;
  coverErrorMessage: string | null = null;
  statusOptions: string[] = statusOptionsFor(null);
  readonly statusPillClass = statusPillClass;

  constructor(
    private itemService: ItemService,
    private mediaService: MediaService,
    private fb: FormBuilder
  ) {
    this.editForm = this.fb.group({
      title: ['', [Validators.required, Validators.maxLength(255)]],
      subtitle: ['', Validators.maxLength(255)],
      creator: ['', Validators.maxLength(255)],
      rating: [null, [Validators.min(0), Validators.max(5)]],
      status: ['', Validators.maxLength(32)],
      notes: ['', Validators.maxLength(10000)],
      tagsText: [''],
      metadataText: ['{}']
    });
  }

  ngOnInit(): void {
    if (!this.itemId) {
      this.loading = false;
      this.errorMessage = 'Identifiant de l’élément introuvable.';
      return;
    }

    this.loadItem();
  }

  loadItem(): void {
    this.loading = true;
    this.errorMessage = null;
    this.itemService.getItemById(this.itemId).subscribe({
      next: (item) => {
        this.item = item;
        this.loading = false;
        if (item.coverMediaId) {
          this.loadCover(item.coverMediaId);
        }
      },
      error: (error) => {
        this.loading = false;
        this.errorMessage = 'Impossible de charger cet élément.';
        console.error(error);
      }
    });
  }

  onCoverFileSelected(event: Event): void {
    const input = event.target;
    if (!(input instanceof HTMLInputElement)) {
      this.coverErrorMessage = 'Sélection de fichier invalide.';
      return;
    }

    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }

    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)
        || file.size === 0 || file.size > 5 * 1024 * 1024) {
      this.coverErrorMessage = 'Choisissez une image JPEG, PNG ou WebP de 5 Mo maximum.';
      return;
    }

    const itemId = this.item?.id;
    if (!itemId) {
      this.coverErrorMessage = 'Élément introuvable.';
      return;
    }

    this.coverUploading = true;
    this.coverErrorMessage = null;
    this.mediaService.upload(file).pipe(
      switchMap((uploadedMedia) =>
        this.itemService.updateItem(itemId, { coverMediaId: uploadedMedia.id }).pipe(
          switchMap((updatedItem) =>
            this.mediaService.getMediaById(uploadedMedia.id).pipe(
              map((media) => ({ updatedItem, media }))
            )
          )
        )
      )
    ).subscribe({
      next: ({ updatedItem, media }) => {
        this.item = updatedItem;
        this.item.coverUrl = media.thumbnailLargeUrl || media.objectKey;
        this.coverUploading = false;
      },
      error: (error: unknown) => {
        this.coverUploading = false;
        this.coverErrorMessage = 'Impossible de mettre à jour la couverture. Réessayez.';
        console.error(error);
      }
    });
  }

  startEditing(): void {
    if (!this.item) {
      return;
    }
    this.editErrorMessage = null;
    this.statusOptions = statusOptionsFor(this.item.status);
    this.editForm.reset({
      title: this.item.title,
      subtitle: this.item.subtitle ?? '',
      creator: this.item.creator ?? '',
      rating: this.item.rating,
      status: this.item.status ?? '',
      notes: this.item.notes ?? '',
      tagsText: this.item.tags.join(', '),
      metadataText: JSON.stringify(this.item.metadata ?? {}, null, 2)
    });
    this.editing = true;
  }

  saveItem(): void {
    if (!this.item || this.editForm.invalid || this.saving) {
      this.editForm.markAllAsTouched();
      return;
    }

    const form = this.editForm.getRawValue();
    let metadata: Record<string, unknown>;
    try {
      metadata = JSON.parse(form.metadataText || '{}') as Record<string, unknown>;
      if (!metadata || Array.isArray(metadata) || typeof metadata !== 'object') {
        throw new Error('Metadata must be a JSON object');
      }
    } catch (error) {
      this.editErrorMessage = 'Les métadonnées doivent être un objet JSON valide.';
      console.error(error);
      return;
    }

    const tags = [...new Set(String(form.tagsText ?? '')
      .split(',')
      .map((tag) => tag.trim().replace(/^#/, '').toLowerCase())
      .filter(Boolean))];
    this.saving = true;
    this.editErrorMessage = null;
    this.itemService.replaceItem(this.item.id, {
      title: String(form.title).trim(),
      subtitle: String(form.subtitle ?? '').trim() || null,
      creator: String(form.creator ?? '').trim() || null,
      coverMediaId: this.item.coverMediaId,
      rating: form.rating === null || form.rating === '' ? null : Number(form.rating),
      status: String(form.status ?? '').trim() || null,
      notes: String(form.notes ?? '').trim() || null,
      metadata,
      tags
    }).subscribe({
      next: (item) => {
        this.item = { ...item, coverUrl: this.item?.coverUrl ?? null };
        this.saving = false;
        this.editing = false;
      },
      error: (error: unknown) => {
        this.saving = false;
        this.editErrorMessage = 'Impossible d’enregistrer les modifications.';
        console.error(error);
      }
    });
  }

  deleteItem(): void {
    if (!this.item || this.deleting
        || !window.confirm(`Supprimer « ${this.item.title} » définitivement ?`)) {
      return;
    }
    this.deleting = true;
    this.itemService.deleteItem(this.item.id).subscribe({
      next: () => this.close.emit(),
      error: (error: unknown) => {
        this.deleting = false;
        this.editErrorMessage = 'Impossible de supprimer cet élément.';
        console.error(error);
      }
    });
  }

  useAsCollectionCover(): void {
    if (this.item) {
      this.coverSelected.emit(this.item.id);
    }
  }

  private loadCover(mediaId: string): void {
    this.mediaService.getMediaById(mediaId).subscribe({
      next: (media) => {
        if (this.item?.coverMediaId === mediaId) {
          this.item.coverUrl = media.thumbnailLargeUrl || media.objectKey;
        }
      },
      error: (error: unknown) => {
        this.coverErrorMessage = 'Impossible de charger la couverture.';
        console.error(error);
      }
    });
  }

  getMetadataKeys(): string[] {
    return this.item?.metadata ? Object.keys(this.item.metadata) : [];
  }

  formatMetadata(value: unknown): string {
    return typeof value === 'string' ? value : JSON.stringify(value) ?? '';
  }

  closeModal(): void {
    this.close.emit();
  }
}