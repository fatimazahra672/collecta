import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { collectionTypeLabel } from '../../shared/item-options';

interface CollectionOption {
  id: string;
  name: string;
  type?: string;
}

interface ImportSummary {
  created: number;
  duplicates: number;
  errors: number;
  detail: string | null;
}

@Component({
  selector: 'app-import',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './import.component.html',
  styleUrls: ['./import.component.css']
})
export class ImportComponent implements OnInit, OnDestroy {
  private readonly apiUrl = 'http://localhost:8085/api/v1';
  readonly typeLabel = collectionTypeLabel;

  collections: CollectionOption[] = [];
  collectionsLoading = false;
  isDragging = false;
  selectedCollectionId: string | null = null;

  selectedFile: File | null = null;
  uploading = false;

  jobId: string | null = null;
  status: string | null = null;
  progress = 0;
  processedRows = 0;
  totalRows = 0;
  summary: string | null = null;
  error: string | null = null;

  private pollTimer: ReturnType<typeof setInterval> | null = null;
  private dragDepth = 0;

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.loadCollections();
  }

  ngOnDestroy(): void {
    this.stopPolling();
  }

  loadCollections(): void {
    this.collectionsLoading = true;
    this.http.get<any>(`${this.apiUrl}/collections?size=100`).subscribe({
      next: (res) => {
        // La réponse peut être une liste simple ou une page { content: [...] } / { items: [...] }
        const list = Array.isArray(res) ? res : (res?.content ?? res?.items ?? []);
        this.collections = list.map((c: any) => ({ id: c.id, name: c.name, type: c.type }));
        if (this.collections.length === 1) {
          this.selectedCollectionId = this.collections[0].id;
        }
        this.collectionsLoading = false;
      },
      error: () => {
        this.error = 'Impossible de charger vos collections.';
        this.collectionsLoading = false;
      }
    });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    input.value = '';
    this.setSelectedFile(file);
  }

  onDragEnter(event: DragEvent): void {
    event.preventDefault();
    if (this.uploading || this.isRunning) return;
    this.dragDepth++;
    this.isDragging = true;
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    if (this.uploading || this.isRunning) return;
    this.dragDepth = Math.max(0, this.dragDepth - 1);
    this.isDragging = this.dragDepth > 0;
  }

  onDragOver(event: DragEvent): void {
    event.preventDefault();
  }

  onFileDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragDepth = 0;
    this.isDragging = false;
    if (this.uploading || this.isRunning) return;
    this.setSelectedFile(event.dataTransfer?.files[0] ?? null);
  }

  removeSelectedFile(): void {
    this.selectedFile = null;
    this.error = null;
  }

  formatFileSize(size: number): string {
    if (size < 1024) return `${size} o`;
    if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} Ko`;
    return `${(size / (1024 * 1024)).toFixed(1)} Mo`;
  }

  get parsedSummary(): ImportSummary | null {
    if (!this.summary) return null;
    const match = this.summary.match(
      /^(\d+) élément\(s\) créé\(s\) · (\d+) doublon\(s\) ignoré\(s\) · (\d+) erreur\(s\)(?: — (.*))?$/
    );
    if (!match) return null;
    return {
      created: Number(match[1]),
      duplicates: Number(match[2]),
      errors: Number(match[3]),
      detail: match[4] ?? null
    };
  }

  get canUpload(): boolean {
    return !!this.selectedFile && !!this.selectedCollectionId && !this.uploading && !this.isRunning;
  }

  get isRunning(): boolean {
    return this.status === 'PROCESSING';
  }

  get statusLabel(): string {
    switch (this.status) {
      case 'PROCESSING': return 'Import en cours…';
      case 'COMPLETED': return 'Import terminé';
      case 'FAILED': return 'Import en échec';
      default: return this.status ?? '';
    }
  }

  upload(): void {
    if (!this.selectedFile || !this.selectedCollectionId || this.uploading || this.isRunning) return;

    this.stopPolling();
    this.resetJob();
    this.uploading = true;

    const formData = new FormData();
    formData.append('file', this.selectedFile);
    formData.append('collectionId', this.selectedCollectionId);

    this.http.post<any>(`${this.apiUrl}/imports`, formData).subscribe({
      next: (res) => {
        this.uploading = false;
        this.applyJob(res);
        this.pollProgress();
      },
      error: (err) => {
        this.uploading = false;
        this.error = err?.error?.message ?? 'Erreur lors de l\'import.';
      }
    });
  }

  private pollProgress(): void {
    if (!this.jobId) return;
    this.pollTimer = setInterval(() => {
      this.http.get<any>(`${this.apiUrl}/imports/${this.jobId}`).subscribe({
        next: (res) => {
          this.applyJob(res);
          if (res.status === 'COMPLETED' || res.status === 'FAILED') {
            this.stopPolling();
          }
        },
        error: () => {
          this.error = 'Impossible de suivre la progression de l\'import.';
          this.stopPolling();
        }
      });
    }, 2000);
  }

  private applyJob(job: any): void {
    this.jobId = job.id;
    this.status = job.status;
    this.processedRows = job.processedRows ?? 0;
    this.totalRows = job.totalRows ?? 0;
    this.progress = this.totalRows > 0 ? Math.round((this.processedRows / this.totalRows) * 100) : 0;
    // À la fin, errorMessage contient le résumé : créés · doublons · erreurs
    this.summary = job.errorMessage ?? null;
  }

  private setSelectedFile(file: File | null): void {
    if (!file) return;
    this.error = null;
    if (!file.name.toLowerCase().endsWith('.csv') || file.size === 0) {
      this.selectedFile = null;
      this.error = 'Sélectionnez un fichier CSV non vide.';
      return;
    }
    this.selectedFile = file;
  }

  private resetJob(): void {
    this.jobId = null;
    this.status = null;
    this.progress = 0;
    this.processedRows = 0;
    this.totalRows = 0;
    this.summary = null;
    this.error = null;
  }

  private stopPolling(): void {
    if (this.pollTimer) {
      clearInterval(this.pollTimer);
      this.pollTimer = null;
    }
  }
}