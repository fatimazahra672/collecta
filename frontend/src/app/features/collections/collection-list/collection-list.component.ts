import { Component, DestroyRef, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, debounceTime, distinctUntilChanged, forkJoin, map, of, switchMap } from 'rxjs';
import { CollectionService, Collection, CreateCollectionRequest } from '../../../core/services/collection.service';
import { ItemService } from '../../../core/services/item.service';
import { MediaService } from '../../../core/services/media.service';
import { COLLECTION_TYPES, collectionTypeLabel, placeholderColor, typeOptionsFor } from '../../../shared/item-options';

@Component({
  selector: 'app-collection-list',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './collection-list.component.html',
  styleUrl: './collection-list.component.css'
})
export class CollectionListComponent implements OnInit {
  collections: Collection[] = [];
  loading = true;
  errorMessage: string | null = null;
  createDialogOpen = false;
  creating = false;
  createErrorMessage: string | null = null;
  editDialogOpen = false;
  editingCollectionId: string | null = null;
  deletingCollectionId: string | null = null;
  searchQuery = '';
  deleteErrorMessage: string | null = null;
  countErrorMessage: string | null = null;
  createForm: FormGroup;
  private readonly searchChanges$ = new Subject<string>();

  typeOptions = COLLECTION_TYPES;
  readonly typeLabel = collectionTypeLabel;
  readonly placeholderColor = placeholderColor;

  constructor(
    private fb: FormBuilder,
    private collectionService: CollectionService,
    private itemService: ItemService,
    private mediaService: MediaService,
    private destroyRef: DestroyRef
  ) {
    this.createForm = this.fb.group({
      name: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(120)]],
      description: ['', Validators.maxLength(2000)],
      type: ['book', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(32)]]
    });
  }

  ngOnInit(): void {
    this.searchChanges$.pipe(
      debounceTime(250),
      distinctUntilChanged(),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe(() => this.loadCollections());
    this.loadCollections();
  }

  loadCollections(): void {
    this.loading = true;
    this.collectionService.getMyCollections(this.searchQuery).subscribe({
      next: (data) => {
        this.collections = data.content;
        this.loading = false;
        this.errorMessage = null;
        this.countErrorMessage = null;
        this.loadCardDetails();
      },
      error: (err) => {
        this.loading = false;
        this.errorMessage = 'Impossible de charger vos collections.';
        console.error(err);
      }
    });
  }

  onSearchChange(event: Event): void {
    const target = event.target;
    if (target instanceof HTMLInputElement) {
      this.searchQuery = target.value;
      this.searchChanges$.next(this.searchQuery);
    }
  }

  private loadCardDetails(): void {
    if (!this.collections.length) {
      return;
    }

    this.itemService.getCollectionCounts(this.collections.map((collection) => collection.id)).pipe(
      catchError((error: unknown) => {
        this.countErrorMessage = 'Les nombres d’éléments sont indisponibles pour le moment.';
        console.error(error);
        return of([]);
      }),
      switchMap((counts) => {
        const countById = new Map(counts.map((entry) => [entry.collectionId, entry.itemCount]));
        const getCount = (collectionId: string): number | undefined =>
          this.countErrorMessage ? undefined : countById.get(collectionId) ?? 0;
        const details = this.collections.map((collection) => {
          if (!collection.coverItemId) {
            return of({ ...collection, itemCount: getCount(collection.id) });
          }
          return this.itemService.getItemById(collection.coverItemId).pipe(
            switchMap((item) => item.coverMediaId
              ? this.mediaService.getMediaById(item.coverMediaId).pipe(
                  map((media) => ({
                    ...collection,
                    itemCount: getCount(collection.id),
                    coverUrl: media.thumbnailLargeUrl || media.objectKey
                  }))
                )
              : of({ ...collection, itemCount: getCount(collection.id) })),
            catchError((error: unknown) => {
              console.error(error);
              return of({ ...collection, itemCount: getCount(collection.id) });
            })
          );
        });
        return forkJoin(details);
      }),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe({
      next: (collections) => this.collections = collections,
      error: (error: unknown) => {
        this.countErrorMessage = 'Impossible de charger les couvertures de vos collections.';
        console.error(error);
      }
    });
  }

  openCreateDialog(): void {
    this.editingCollectionId = null;
    this.typeOptions = typeOptionsFor(null);
    this.createForm.reset({ name: '', description: '', type: 'book' });
    this.createErrorMessage = null;
    this.createDialogOpen = true;
  }

  closeCreateDialog(): void {
    this.createDialogOpen = false;
    this.editDialogOpen = false;
    this.editingCollectionId = null;
    this.createErrorMessage = null;
  }

  openEditDialog(collection: Collection, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.editingCollectionId = collection.id;
    this.typeOptions = typeOptionsFor(collection.type);
    this.createDialogOpen = true;
    this.editDialogOpen = true;
    this.createErrorMessage = null;
    this.createForm.reset({
      name: collection.name,
      description: collection.description ?? '',
      type: collection.type
    });
  }

  createCollection(): void {
    if (this.createForm.invalid || this.creating) {
      this.createForm.markAllAsTouched();
      return;
    }

    const formValue = this.createForm.getRawValue();
    const request: CreateCollectionRequest = {
      name: formValue.name.trim(),
      description: formValue.description.trim() || null,
      type: formValue.type.trim()
    };
    this.creating = true;
    this.createErrorMessage = null;

    const saveRequest = this.editingCollectionId
      ? this.collectionService.updateCollection(this.editingCollectionId, request)
      : this.collectionService.createCollection(request);
    saveRequest.subscribe({
      next: () => {
        this.creating = false;
        this.createDialogOpen = false;
        this.editDialogOpen = false;
        this.editingCollectionId = null;
        this.createForm.reset({ name: '', description: '', type: 'book' });
        this.loadCollections();
      },
      error: (error) => {
        this.creating = false;
        this.createErrorMessage = 'Impossible de créer la collection. Réessayez.';
        console.error(error);
      }
    });
  }

  deleteCollection(collection: Collection, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    if (this.deletingCollectionId || !window.confirm(
      `Supprimer « ${collection.name} » et tous ses éléments ? Cette action est définitive.`
    )) {
      return;
    }

    this.deletingCollectionId = collection.id;
    this.deleteErrorMessage = null;
    this.itemService.deleteCollectionItems(collection.id).pipe(
      switchMap(() => this.collectionService.deleteCollection(collection.id))
    ).subscribe({
      next: () => {
        this.deletingCollectionId = null;
        this.loadCollections();
      },
      error: (error: unknown) => {
        this.deletingCollectionId = null;
        this.deleteErrorMessage = 'Impossible de supprimer cette collection.';
        console.error(error);
      }
    });
  }
}