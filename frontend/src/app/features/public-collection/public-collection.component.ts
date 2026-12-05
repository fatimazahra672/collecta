import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, forkJoin, map, Observable, of, switchMap } from 'rxjs';
import { CollectionService, PublicCollection } from '../../core/services/collection.service';
import { ItemService, PublicItem } from '../../core/services/item.service';
import { MediaService } from '../../core/services/media.service';

@Component({
  selector: 'app-public-collection',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './public-collection.component.html'
})
export class PublicCollectionComponent implements OnInit {
  collection: PublicCollection | null = null;
  items: PublicItem[] = [];
  loading = true;
  loadingMore = false;
  itemCount = 0;
  private shareToken: string | null = null;
  private nextPage = 1;
  errorMessage: string | null = null;

  constructor(
    private route: ActivatedRoute,
    private collections: CollectionService,
    private itemService: ItemService,
    private mediaService: MediaService
  ) {}

  ngOnInit(): void {
    const token = this.route.snapshot.paramMap.get('token');
    if (!token) {
      this.loading = false;
      this.errorMessage = 'Lien de partage invalide.';
      return;
    }
    this.shareToken = token;

    forkJoin({
      collection: this.collections.getPublicCollection(token),
      items: this.itemService.getPublicItems(token)
    }).pipe(
      switchMap(({ collection, items }) => {
        this.itemCount = items.totalElements;
        const collectionCover = collection.coverMediaId
          ? this.mediaService.getPublicMediaById(collection.coverMediaId).pipe(
              map((media) => media.thumbnailLargeUrl || media.thumbnailSmallUrl || media.objectKey),
              catchError((error: unknown) => {
                console.error(error);
                return of(null);
              })
            )
          : of(null);
        return forkJoin({
          items: this.loadCovers(items.content),
          coverUrl: collectionCover
        }).pipe(
          map(({ items: loadedItems, coverUrl }) => {
            this.collection = { ...collection, coverUrl };
            return loadedItems;
          })
        );
      })
    ).subscribe({
      next: (items) => {
        this.items = items;
        this.loading = false;
      },
      error: (error: unknown) => {
        this.loading = false;
        this.errorMessage = 'Cette collection est introuvable ou son partage a été révoqué.';
        console.error(error);
      }
    });
  }

  loadMore(): void {
    if (!this.shareToken || this.loadingMore || this.items.length >= this.itemCount) {
      return;
    }
    this.loadingMore = true;
    this.itemService.getPublicItems(this.shareToken, this.nextPage).pipe(
      switchMap((page) => this.loadCovers(page.content))
    ).subscribe({
      next: (items) => {
        this.items = [...this.items, ...items];
        this.nextPage += 1;
        this.loadingMore = false;
      },
      error: (error: unknown) => {
        this.loadingMore = false;
        this.errorMessage = 'Impossible de charger la suite de cette collection.';
        console.error(error);
      }
    });
  }

  private loadCovers(items: PublicItem[]): Observable<PublicItem[]> {
    const withCovers = items.map((item) => item.coverMediaId
          ? this.mediaService.getPublicMediaById(item.coverMediaId).pipe(
              map((media) => ({
                ...item,
                coverUrl: media.thumbnailSmallUrl || media.thumbnailLargeUrl || media.objectKey
              })),
              catchError((error: unknown) => {
                console.error(error);
                return of(item);
              })
            )
          : of(item));
    return withCovers.length ? forkJoin(withCovers) : of([]);
  }
}
