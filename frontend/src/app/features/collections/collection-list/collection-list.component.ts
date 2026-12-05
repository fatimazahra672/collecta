import { Component, DestroyRef, HostListener, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, debounceTime, distinctUntilChanged, forkJoin, map, of, switchMap, tap } from 'rxjs';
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
  selectedCoverFile: File | null = null;
  coverPreviewUrl: string | null = null;
  coverSelectionInvalid = false;
  editDialogOpen = false;
  editingCollectionId: string | null = null;
  deletingCollectionId: string | null = null;
  openMenuCollectionId: string | null = null;
  expandedDescriptionCollectionId: string | null = null;
  searchQuery = '';
  selectedType = '';
  deleteErrorMessage: string | null = null;
  countErrorMessage: string | null = null;
  createForm: FormGroup;
  private readonly searchChanges$ = new Subject<string>();
  private uploadedCoverMediaId: string | null = null;

  typeOptions = COLLECTION_TYPES;
  readonly typeLabel = collectionTypeLabel;
  readonly placeholderColor = placeholderColor;

  get collectionTypeFilters(): { value: string; label: string }[] {
    const types = new Map<string, { value: string; label: string }>();
    const addFilter = (label: string): void => {
      const normalizedLabel = label.trim().toLowerCase();
      if (normalizedLabel && !types.has(normalizedLabel)) {
        types.set(normalizedLabel, { value: normalizedLabel, label });
      }
    };

    for (const { label } of COLLECTION_TYPES) {
      addFilter(label);
    }

    for (const collection of this.collections) {
      const value = collection.type.trim();
      if (value) {
        addFilter(this.typeLabel(value));
      }
    }

    return Array.from(types.values()).sort((a, b) => a.label.localeCompare(b.label, 'fr'));
  }

  get filteredCollections(): Collection[] {
    if (!this.selectedType) {
      return this.collections;
    }

    return this.collections.filter(
      (collection) => this.typeLabel(collection.type).trim().toLowerCase() === this.selectedType
    );
  }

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
      type: ['book', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(32)]],
      customType: ['', Validators.maxLength(32)]
    });
    this.updateCustomTypeValidation('book');
    this.createForm.get('type')?.valueChanges.pipe(
      takeUntilDestroyed(this.destroyRef)
    ).subscribe((type: string) => this.updateCustomTypeValidation(type));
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

  onTypeFilterChange(event: Event): void {
    const target = event.target;
    if (target instanceof HTMLSelectElement) {
      this.selectedType = target.value;
    }
  }

  clearSearch(): void {
    this.searchQuery = '';
    this.searchChanges$.next('');
  }

  clearFilters(): void {
    this.selectedType = '';
    if (this.searchQuery) {
      this.clearSearch();
    }
  }

  toggleCollectionMenu(collectionId: string, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.openMenuCollectionId = this.openMenuCollectionId === collectionId ? null : collectionId;
  }

  toggleDescription(collectionId: string, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.expandedDescriptionCollectionId =
      this.expandedDescriptionCollectionId === collectionId ? null : collectionId;
  }

  @HostListener('document:click')
  @HostListener('document:keydown.escape')
  closeCollectionMenu(): void {
    this.openMenuCollectionId = null;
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
          if (collection.coverMediaId) {
            return this.mediaService.getMediaById(collection.coverMediaId).pipe(
              map((media) => ({
                ...collection,
                itemCount: getCount(collection.id),
                coverUrl: media.thumbnailLargeUrl || media.objectKey
              })),
              catchError((error: unknown) => {
                console.error(error);
                return of({ ...collection, itemCount: getCount(collection.id) });
              })
            );
          }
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
    this.clearCollectionCoverSelection();
    this.editingCollectionId = null;
    this.typeOptions = typeOptionsFor(null);
    this.createForm.reset({ name: '', description: '', type: 'book', customType: '' });
    this.createErrorMessage = null;
    this.createDialogOpen = true;
  }

  closeCreateDialog(): void {
    this.createDialogOpen = false;
    this.editDialogOpen = false;
    this.editingCollectionId = null;
    this.createErrorMessage = null;
    this.clearCollectionCoverSelection();
  }

  openEditDialog(collection: Collection, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.openMenuCollectionId = null;
    this.clearCollectionCoverSelection();
    this.editingCollectionId = collection.id;
    this.typeOptions = typeOptionsFor(collection.type);
    this.createDialogOpen = true;
    this.editDialogOpen = true;
    this.createErrorMessage = null;
    this.createForm.reset({
      name: collection.name,
      description: collection.description ?? '',
      type: collection.type,
      customType: ''
    });
  }

  onCollectionCoverSelected(event: Event): void {
    const input = event.target;
    if (!(input instanceof HTMLInputElement)) {
      return;
    }

    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }

    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)
        || file.size === 0 || file.size > 5 * 1024 * 1024) {
      this.clearCollectionCoverSelection();
      this.coverSelectionInvalid = true;
      this.createErrorMessage = 'Choisissez une image JPEG, PNG ou WebP de 5 Mo maximum.';
      return;
    }

    this.clearCollectionCoverSelection();
    this.selectedCoverFile = file;
    this.coverPreviewUrl = URL.createObjectURL(file);
    this.createErrorMessage = null;
  }

  clearCollectionCoverSelection(): void {
    if (this.coverPreviewUrl) {
      URL.revokeObjectURL(this.coverPreviewUrl);
    }
    this.selectedCoverFile = null;
    this.coverPreviewUrl = null;
    this.uploadedCoverMediaId = null;
    this.coverSelectionInvalid = false;
  }

  createCollection(): void {
    if (this.createForm.invalid || this.creating || this.coverSelectionInvalid) {
      this.createForm.markAllAsTouched();
      return;
    }

    const formValue = this.createForm.getRawValue();
    const request: CreateCollectionRequest = {
      name: formValue.name.trim(),
      description: formValue.description.trim() || null,
      type: (formValue.type === 'other' ? formValue.customType : formValue.type).trim()
    };
    this.creating = true;
    this.createErrorMessage = null;

    const saveRequest = this.editingCollectionId
      ? this.collectionService.updateCollection(this.editingCollectionId, request)
      : this.createCollectionWithCover(request);
    saveRequest.subscribe({
      next: () => {
        this.creating = false;
        this.createDialogOpen = false;
        this.editDialogOpen = false;
        this.editingCollectionId = null;
        this.createForm.reset({ name: '', description: '', type: 'book', customType: '' });
        this.clearCollectionCoverSelection();
        this.loadCollections();
      },
      error: (error) => {
        this.creating = false;
        this.createErrorMessage = this.selectedCoverFile && !this.uploadedCoverMediaId
          ? 'Impossible d’envoyer la couverture. Vérifiez le format et réessayez.'
          : 'Impossible de créer la collection. Réessayez.';
        console.error(error);
      }
    });
  }

  private createCollectionWithCover(request: CreateCollectionRequest) {
    if (!this.selectedCoverFile) {
      return this.collectionService.createCollection(request);
    }
    if (this.uploadedCoverMediaId) {
      return this.collectionService.createCollection({
        ...request,
        coverMediaId: this.uploadedCoverMediaId
      });
    }

    return this.mediaService.upload(this.selectedCoverFile).pipe(
      tap((media) => this.uploadedCoverMediaId = media.id),
      switchMap((media) => this.collectionService.createCollection({
        ...request,
        coverMediaId: media.id
      }))
    );
  }

  deleteCollection(collection: Collection, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.openMenuCollectionId = null;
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

  private updateCustomTypeValidation(type: string): void {
    const customTypeControl = this.createForm.get('customType');
    if (type === 'other') {
      customTypeControl?.setValidators([
        Validators.required,
        Validators.pattern(/\S/),
        Validators.maxLength(32)
      ]);
    } else {
      customTypeControl?.setValidators(Validators.maxLength(32));
      customTypeControl?.setValue('', { emitEvent: false });
    }
    customTypeControl?.updateValueAndValidity({ emitEvent: false });
  }
}