import { Component, forwardRef, Input } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

/**
 * Note de 1 à 5 étoiles, utilisable avec formControlName.
 * Un second clic sur l'étoile sélectionnée remet la note à « non noté » (null).
 */
@Component({
  selector: 'app-star-rating',
  standalone: true,
  providers: [{
    provide: NG_VALUE_ACCESSOR,
    useExisting: forwardRef(() => StarRatingComponent),
    multi: true
  }],
  template: `
    <div class="flex items-center gap-1" role="radiogroup" [attr.aria-label]="label">
      @for (star of stars; track star) {
        <button type="button" role="radio" [attr.aria-checked]="value === star"
          [attr.aria-label]="star + (star > 1 ? ' étoiles' : ' étoile')"
          [disabled]="disabled" (click)="select(star)"
          class="text-3xl leading-none transition hover:scale-110 disabled:cursor-not-allowed disabled:opacity-50"
          [class.text-amber-400]="value !== null && star <= value"
          [class.text-gray-300]="value === null || star > value">★</button>
      }
      <span class="ml-2 text-sm text-gray-500">{{ value === null ? 'Non noté' : value + ' / 5' }}</span>
    </div>
  `
})
export class StarRatingComponent implements ControlValueAccessor {
  @Input() label = 'Note';
  readonly stars = [1, 2, 3, 4, 5];
  value: number | null = null;
  disabled = false;

  private onChange: (value: number | null) => void = () => {};
  private onTouched: () => void = () => {};

  writeValue(value: number | null): void {
    this.value = value ?? null;
  }

  registerOnChange(fn: (value: number | null) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabled = isDisabled;
  }

  select(star: number): void {
    this.value = this.value === star ? null : star;
    this.onChange(this.value);
    this.onTouched();
  }
}
