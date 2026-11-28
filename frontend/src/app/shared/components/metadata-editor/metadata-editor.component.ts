import { Component, forwardRef, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

interface MetadataRow {
  key: string;
  value: string;
  /** Valeur d'origine quand elle n'est pas un texte simple (objet, tableau) : conservée si non modifiée. */
  original?: unknown;
  originalText?: string;
}

/**
 * Éditeur de métadonnées : une liste de paires clé / valeur, utilisable avec formControlName.
 * La valeur du formulaire est un objet (Record<string, unknown>), comme attendu par l'API.
 *  - « 320 » devient le nombre 320, « true » / « false » deviennent des booléens ;
 *  - tout le reste reste du texte (« 0612 » ne perd donc pas son zéro) ;
 *  - une valeur imbriquée (objet / tableau) déjà enregistrée est conservée telle quelle si on ne la modifie pas.
 */
@Component({
  selector: 'app-metadata-editor',
  standalone: true,
  imports: [FormsModule],
  providers: [{
    provide: NG_VALUE_ACCESSOR,
    useExisting: forwardRef(() => MetadataEditorComponent),
    multi: true
  }],
  template: `
    <div class="space-y-2">
      @for (row of rows; track $index; let i = $index) {
        <div class="flex items-start gap-2">
          <input type="text" [ngModel]="row.key" (ngModelChange)="update(i, 'key', $event)" (blur)="touch()"
            [disabled]="disabled" maxlength="64" placeholder="Champ (ex. pages)"
            [attr.aria-label]="'Nom du champ ' + (i + 1)"
            class="w-2/5 rounded-lg border border-gray-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200" />
          <input type="text" [ngModel]="row.value" (ngModelChange)="update(i, 'value', $event)" (blur)="touch()"
            [disabled]="disabled" placeholder="Valeur (ex. 320)"
            [attr.aria-label]="'Valeur du champ ' + (i + 1)"
            class="min-w-0 flex-1 rounded-lg border border-gray-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200" />
          <button type="button" (click)="remove(i)" [disabled]="disabled"
            [attr.aria-label]="'Supprimer le champ ' + (i + 1)"
            class="rounded-lg px-3 py-2 text-lg leading-none text-gray-400 hover:bg-red-50 hover:text-red-600 disabled:opacity-50">×</button>
        </div>
        @if (isDuplicate(i)) {
          <p class="-mt-1 text-xs text-amber-700">Ce nom est déjà utilisé : seule la dernière valeur sera conservée.</p>
        }
      }
      <button type="button" (click)="add()" [disabled]="disabled"
        class="text-sm font-semibold text-indigo-600 hover:underline disabled:opacity-50">+ Ajouter un champ</button>
      @if (rows.length === 0) {
        <p class="text-xs text-gray-500">{{ hint }}</p>
      }
    </div>
  `
})
export class MetadataEditorComponent implements ControlValueAccessor {
  @Input() hint = 'Exemples : pages, éditeur, année, format…';

  rows: MetadataRow[] = [];
  disabled = false;

  private onChange: (value: Record<string, unknown>) => void = () => {};
  private onTouched: () => void = () => {};

  writeValue(value: Record<string, unknown> | null): void {
    this.rows = Object.entries(value ?? {}).map(([key, raw]) => {
      if (typeof raw === 'string') {
        return { key, value: raw };
      }
      if (raw !== null && typeof raw === 'object') {
        const text = JSON.stringify(raw) ?? '';
        return { key, value: text, original: raw, originalText: text };
      }
      return { key, value: String(raw ?? '') };
    });
  }

  registerOnChange(fn: (value: Record<string, unknown>) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabled = isDisabled;
  }

  add(): void {
    this.rows = [...this.rows, { key: '', value: '' }];
  }

  remove(index: number): void {
    this.rows = this.rows.filter((_, i) => i !== index);
    this.emit();
  }

  update(index: number, field: 'key' | 'value', text: string): void {
    this.rows = this.rows.map((row, i) => i === index ? { ...row, [field]: text } : row);
    this.emit();
  }

  touch(): void {
    this.onTouched();
  }

  isDuplicate(index: number): boolean {
    const key = this.rows[index].key.trim();
    return key !== '' && this.rows.some((row, i) => i !== index && row.key.trim() === key);
  }

  private emit(): void {
    const result: Record<string, unknown> = {};
    for (const row of this.rows) {
      const key = row.key.trim();
      if (!key) {
        continue;
      }
      result[key] = row.original !== undefined && row.value === row.originalText
        ? row.original
        : this.parseValue(row.value);
    }
    this.onChange(result);
  }

  private parseValue(text: string): unknown {
    const value = text.trim();
    if (value === 'true') return true;
    if (value === 'false') return false;
    if (value !== '' && String(Number(value)) === value) return Number(value);
    return text;
  }
}
