import { Component, DestroyRef, HostListener, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Observable, Subject, catchError, debounceTime, distinctUntilChanged, forkJoin, map, of, switchMap, tap } from 'rxjs';
import { Collection, CollectionService } from '../../core/services/collection.service';
import { CreateItemRequest, Item, ItemService } from '../../core/services/item.service';
import { MediaService } from '../../core/services/media.service';
import { ItemDetailComponent } from '../items/item-detail/item-detail.component';
import { StarRatingComponent } from '../../shared/components/star-rating/star-rating.component';
import { MetadataEditorComponent } from '../../shared/components/metadata-editor/metadata-editor.component';
import { DEFAULT_ITEM_STATUS, ITEM_STATUSES, placeholderColor, statusPillClass } from '../../shared/item-options';

@Component({
  selector: 'app-collection-detail',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, ItemDetailComponent, StarRatingComponent, MetadataEditorComponent],
  templateUrl: './collection-detail.component.html',
  styleUrl: './collection-detail.component.css'
})
export class CollectionDetailComponent implements OnInit {
  collectionId: string | null = null;
  collection: Collection | null = null;
  items: Item[] = [];
  availableTags: string[] = [];
  tagsLoading = false;
  tagsErrorMessage: string | null = null;
  tagsExpanded = false;
  selectedCoverItemId: string | null = null;
  savingCollectionCover = false;
  loading = true;
  errorMessage: string | null = null;
  addDialogOpen = false;
  creatingItem = false;
  addErrorMessage: string | null = null;
  selectedCoverFile: File | null = null;
  itemForm: FormGroup;
  shareDialogOpen = false;
  sharing = false;
  revokingShare = false;
  shareUrl: string | null = null;
  shareErrorMessage: string | null = null;
  shareCopied = false;
  selectedItemId: string | null = null;
  openItemMenuId: string | null = null;
  deletingItemId: string | null = null;
  deleteItemErrorMessage: string | null = null;
  openItemInEditMode = false;
  searchQuery = '';
  selectedTag: string | null = null;
  private readonly reloadItems$ = new Subject<void>();
  private readonly searchChanges$ = new Subject<string>();

  readonly statusOptions = ITEM_STATUSES;
  readonly statusPillClass = statusPillClass;
  readonly placeholderColor = placeholderColor;

  constructor(
    private route: ActivatedRoute,
    private itemService: ItemService,
    private collectionService: CollectionService,
    private mediaService: MediaService,
    private fb: FormBuilder,
    private destroyRef: DestroyRef
  ) {
    this.itemForm = this.fb.group({
      title: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(255)]],
      subtitle: ['', Validators.maxLength(255)],
      creator: ['', Validators.maxLength(255)],
      rating: [null, [Validators.min(0), Validators.max(5)]],
      status: [DEFAULT_ITEM_STATUS, Validators.maxLength(32)],
      notes: ['', Validators.maxLength(10000)],
      tagsText: [''],
      metadata: [{}]
    });
  }

  ngOnInit(): void {
    this.collectionId = this.route.snapshot.paramMap.get('id');
    if (this.collectionId) {
      this.collectionService.getCollection(this.collectionId).subscribe({
        next: (collection) => {
          this.collection = collection;
          this.selectedCoverItemId = collection.coverItemId;
        },
        error: (error: unknown) => console.error(error)
      });
      this.loadTags();
    }

    this.reloadItems$.pipe(
      switchMap(() => {
        if (!this.collectionId) {
          this.loading = false;
          this.errorMessage = 'Collection introuvable.';
          return EMPTY;
        }

        this.loading = true;
        this.errorMessage = null;
        return this.itemService.getItemsByCollection(this.collectionId, {
          q: this.searchQuery,
          tag: this.selectedTag ?? undefined
        }).pipe(
          tap((data) => {
            this.items = data.content;
            this.loading = false;
            this.loadItemCovers(data.content);
          }),
          catchError((error: unknown) => {
            this.loading = false;
            this.errorMessage = 'Impossible de charger les éléments de cette collection.';
            console.error(error);
            return EMPTY;
          })
        );
      }),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe();

    this.searchChanges$.pipe(
      debounceTime(300),
      distinctUntilChanged(),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe(() => this.loadItems());

    this.loadItems();
  }

  loadItems(): void {
    this.openItemMenuId = null;
    this.deleteItemErrorMessage = null;
    this.reloadItems$.next();
  }

  onSearchChange(event: Event): void {
    const input = event.target;
    if (input instanceof HTMLInputElement) {
      this.searchQuery = input.value;
      this.searchChanges$.next(this.searchQuery);
    }
  }

  itemCardDetails(item: Item): string {
    return [item.subtitle, item.creator]
      .filter((value): value is string => value !== null && value.trim().length > 0)
      .join(' · ');
  }

  clearSearch(): void {
    this.searchQuery = '';
    this.searchChanges$.next('');
  }

  selectTag(tag: string | null): void {
    this.selectedTag = this.selectedTag === tag ? null : tag;
    this.loadItems();
  }

  clearFilters(): void {
    this.searchQuery = '';
    this.selectedTag = null;
    this.loadItems();
  }

  private loadTags(): void {
    if (!this.collectionId) {
      return;
    }

    this.tagsLoading = true;
    this.tagsErrorMessage = null;
    this.loadCollectionItemPages(this.collectionId).pipe(
      map((items): string[] => [...new Set(items.flatMap((item) => item.tags))].sort((a, b) => a.localeCompare(b))),
      catchError((error: unknown) => {
        this.tagsErrorMessage = 'Impossible de charger les tags de cette collection.';
        console.error(error);
        return of<string[]>([]);
      }),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe((tags) => {
      this.availableTags = tags;
      this.tagsLoading = false;
      if (this.selectedTag && !tags.includes(this.selectedTag)) {
        this.selectedTag = null;
        this.loadItems();
      }
    });
  }

  private loadCollectionItemPages(collectionId: string, page = 0, collected: Item[] = []): Observable<Item[]> {
    return this.itemService.getItemsByCollection(collectionId, { page, size: 100 }).pipe(
      switchMap((response) => {
        const items = [...collected, ...response.content];
        return page + 1 < response.totalPages
          ? this.loadCollectionItemPages(collectionId, page + 1, items)
          : of(items);
      })
    );
  }

  private loadItemCovers(items: Item[]): void {
    const itemsWithCovers = items.filter((item) => item.coverMediaId);
    if (!itemsWithCovers.length) {
      return;
    }

    forkJoin(itemsWithCovers.map((item) =>
      this.mediaService.getMediaById(item.coverMediaId!).pipe(
        map((media) => ({
          id: item.id,
          coverUrl: media.thumbnailLargeUrl || media.objectKey || media.thumbnailSmallUrl
        })),
        catchError((error: unknown) => {
          console.error(error);
          return of({ id: item.id, coverUrl: null });
        })
      )
    )).subscribe((covers) => {
      const coverById = new Map(covers.map((cover) => [cover.id, cover.coverUrl]));
      this.items = this.items.map((item) => ({
        ...item,
        coverUrl: coverById.get(item.id) ?? null
      }));
    });
  }

  onCoverItemChange(event: Event): void {
    const target = event.target;
    if (target instanceof HTMLSelectElement) {
      this.selectedCoverItemId = target.value || null;
    }
  }

  saveCollectionCover(): void {
    if (!this.collectionId || !this.selectedCoverItemId || this.savingCollectionCover) {
      return;
    }

    this.savingCollectionCover = true;
    this.collectionService.updateCollectionFields(this.collectionId, {
      coverItemId: this.selectedCoverItemId
    }).subscribe({
      next: (collection) => {
        this.collection = collection;
        this.savingCollectionCover = false;
      },
      error: (error: unknown) => {
        this.savingCollectionCover = false;
        this.errorMessage = 'Impossible de modifier la couverture de la collection.';
        console.error(error);
      }
    });
  }

  setCollectionCover(itemId: string): void {
    if (!this.collectionId || this.savingCollectionCover) {
      return;
    }
    this.selectedCoverItemId = itemId;
    this.savingCollectionCover = true;
    this.collectionService.updateCollectionFields(this.collectionId, { coverItemId: itemId }).subscribe({
      next: (collection) => {
        this.collection = collection;
        this.savingCollectionCover = false;
      },
      error: (error: unknown) => {
        this.savingCollectionCover = false;
        this.errorMessage = 'Impossible de modifier la couverture de la collection.';
        console.error(error);
      }
    });
  }

  openAddDialog(): void {
    this.addErrorMessage = null;
    this.selectedCoverFile = null;
    this.itemForm.reset({
      title: '', subtitle: '', creator: '', rating: null, status: DEFAULT_ITEM_STATUS,
      notes: '', tagsText: '', metadata: {}
    });
    this.addDialogOpen = true;
  }

  closeAddDialog(): void {
    this.addDialogOpen = false;
    this.selectedCoverFile = null;
    this.addErrorMessage = null;
  }

  onItemCoverSelected(event: Event): void {
    const target = event.target;
    if (!(target instanceof HTMLInputElement)) {
      this.addErrorMessage = 'Sélection de fichier invalide.';
      return;
    }

    const file = target.files?.[0] ?? null;
    target.value = '';
    if (!file) {
      return;
    }
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)
        || file.size === 0 || file.size > 5 * 1024 * 1024) {
      this.addErrorMessage = 'Choisissez une image JPEG, PNG ou WebP de 5 Mo maximum.';
      return;
    }
    this.selectedCoverFile = file;
    this.addErrorMessage = null;
  }

  createItem(): void {
    if (this.itemForm.invalid || this.creatingItem) {
      this.itemForm.markAllAsTouched();
      return;
    }

    if (!this.collectionId) {
      this.addErrorMessage = 'Collection introuvable.';
      return;
    }

    const formValue = this.itemForm.getRawValue();
    const metadata = (formValue.metadata ?? {}) as Record<string, unknown>;
    const request = this.toItemRequest(formValue, metadata, null);

    this.creatingItem = true;
    this.addErrorMessage = null;
    const coverFile = this.selectedCoverFile;
    this.itemService.createItem(this.collectionId, request).subscribe({
      next: (createdItem) => {
        if (!coverFile) {
          this.finishCreateItem();
          return;
        }
        this.mediaService.upload(coverFile).pipe(
          switchMap((media) => this.itemService.updateItem(createdItem.id, { coverMediaId: media.id }))
        ).subscribe({
          next: () => this.finishCreateItem(),
          error: (error: unknown) => {
            this.creatingItem = false;
            this.addDialogOpen = false;
            this.selectedCoverFile = null;
            this.errorMessage = 'Élément créé, mais la couverture n’a pas pu être enregistrée.';
            this.loadItems();
            console.error(error);
          }
        });
      },
      error: (error) => {
        this.creatingItem = false;
        this.addErrorMessage = "Impossible d'ajouter cet élément. Réessayez.";
        console.error(error);
      }
    });
  }

  private finishCreateItem(): void {
    this.creatingItem = false;
    this.addDialogOpen = false;
    this.selectedCoverFile = null;
    this.itemForm.reset({
      title: '', subtitle: '', creator: '', rating: null, status: DEFAULT_ITEM_STATUS,
      notes: '', tagsText: '', metadata: {}
    });
    this.loadTags();
    this.loadItems();
  }

  private toItemRequest(
    formValue: Record<string, unknown>,
    metadata: Record<string, unknown>,
    coverMediaId: string | null
  ): CreateItemRequest {
    const tags = String(formValue['tagsText'] ?? '')
      .split(',')
      .map((tag) => tag.trim().replace(/^#/, '').toLowerCase())
      .filter(Boolean);
    return {
      title: String(formValue['title'] ?? '').trim(),
      subtitle: String(formValue['subtitle'] ?? '').trim() || null,
      creator: String(formValue['creator'] ?? '').trim() || null,
      coverMediaId,
      rating: formValue['rating'] === null || formValue['rating'] === ''
        ? null
        : Number(formValue['rating']),
      status: String(formValue['status'] ?? '').trim() || null,
      notes: String(formValue['notes'] ?? '').trim() || null,
      metadata,
      tags: [...new Set(tags)]
    };
  }

  shareCollection(): void {
    if (this.sharing || this.revokingShare) {
      return;
    }

    if (!this.collectionId) {
      this.shareErrorMessage = 'Collection introuvable.';
      this.shareDialogOpen = true;
      return;
    }

    this.shareDialogOpen = true;
    this.sharing = true;
    this.shareUrl = null;
    this.shareErrorMessage = null;
    this.shareCopied = false;

    if (this.collection?.isPublic && this.collection.shareToken) {
      this.shareUrl = this.collectionService.getPublicUrl(`/public/collections/${this.collection.shareToken}`);
      this.sharing = false;
      return;
    }

    this.collectionService.createShareLink(this.collectionId).subscribe({
      next: (response) => {
        this.shareUrl = this.collectionService.getPublicUrl(response.publicPath);
        if (this.collection) {
          this.collection = {
            ...this.collection,
            isPublic: true,
            shareToken: response.shareToken
          };
        }
        this.sharing = false;
      },
      error: (error) => {
        this.sharing = false;
        this.shareErrorMessage = 'Impossible de générer le lien de partage. Réessayez.';
        console.error(error);
      }
    });
  }

  closeShareDialog(): void {
    this.shareDialogOpen = false;
  }

  revokeShareLink(): void {
    if (!this.collectionId || this.revokingShare) {
      return;
    }
    this.revokingShare = true;
    this.collectionService.revokeShareLink(this.collectionId).subscribe({
      next: () => {
        this.revokingShare = false;
        this.shareUrl = null;
        this.collection = this.collection
          ? { ...this.collection, isPublic: false, shareToken: null }
          : null;
        this.shareDialogOpen = false;
      },
      error: (error: unknown) => {
        this.revokingShare = false;
        this.shareErrorMessage = 'Impossible de désactiver le lien de partage.';
        console.error(error);
      }
    });
  }

  openItemModal(id: string, startInEditMode = false): void {
    this.openItemMenuId = null;
    this.selectedItemId = id;
    this.openItemInEditMode = startInEditMode;
  }

  closeItemModal(): void {
    this.selectedItemId = null;
    this.openItemInEditMode = false;
    this.loadItems();
    this.loadTags();
  }

  toggleItemMenu(itemId: string, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.openItemMenuId = this.openItemMenuId === itemId ? null : itemId;
  }

  openItemForEditing(itemId: string, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.openItemModal(itemId, true);
  }

  deleteItemFromList(item: Item, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.openItemMenuId = null;
    if (this.deletingItemId || !window.confirm(`Supprimer « ${item.title} » définitivement ?`)) {
      return;
    }

    this.deletingItemId = item.id;
    this.deleteItemErrorMessage = null;
    this.itemService.deleteItem(item.id).subscribe({
      next: () => {
        this.deletingItemId = null;
        if (this.selectedCoverItemId === item.id) {
          this.selectedCoverItemId = null;
        }
        this.loadItems();
        this.loadTags();
      },
      error: (error: unknown) => {
        this.deletingItemId = null;
        this.deleteItemErrorMessage = 'Impossible de supprimer cet élément.';
        console.error(error);
      }
    });
  }

  @HostListener('document:click')
  @HostListener('document:keydown.escape')
  closeItemMenu(): void {
    this.openItemMenuId = null;
  }

  async copyShareLink(): Promise<void> {
    if (!this.shareUrl) {
      return;
    }

    try {
      await navigator.clipboard.writeText(this.shareUrl);
      this.shareCopied = true;
      this.shareErrorMessage = null;
    } catch (error) {
      this.shareErrorMessage = 'Copie impossible. Sélectionnez et copiez le lien manuellement.';
      console.error(error);
    }
  }
}