/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    "./src/**/*.{html,ts}",
  ],
  theme: {
    extend: {
      colors: {
        primary: {
          DEFAULT: 'var(--color-primary)',
          dark: 'var(--color-primary-dark)',
          light: 'var(--color-primary-light)',
        },
        'primary-border': 'var(--color-primary-border)',
        'primary-chip-text': 'var(--color-primary-chip-text)',
        ink: 'var(--color-ink)',
        text: 'var(--color-text)',
        muted: 'var(--color-muted)',
        subtle: 'var(--color-subtle)',
        border: 'var(--color-border)',
        'border-strong': 'var(--color-border-strong)',
        bg: 'var(--color-bg)',
        surface: 'var(--color-surface)',
        overlay: 'var(--color-overlay)',
        success: {
          DEFAULT: 'var(--color-success)',
          bg: 'var(--color-success-bg)',
          text: 'var(--color-success-text)',
        },
        info: {
          bg: 'var(--color-info-bg)',
          text: 'var(--color-info-text)',
        },
        warning: {
          bg: 'var(--color-warning-bg)',
          text: 'var(--color-warning-text)',
        },
        star: 'var(--color-star)',
        'star-empty': 'var(--color-star-empty)',
        danger: {
          DEFAULT: 'var(--color-danger)',
          bg: 'var(--color-danger-bg)',
          text: 'var(--color-danger-text)',
        },
        'neutral-badge': {
          bg: 'var(--color-neutral-badge-bg)',
          text: 'var(--color-neutral-badge-text)',
        },
        note: {
          bg: 'var(--color-note-bg)',
          border: 'var(--color-note-border)',
          text: 'var(--color-note-text)',
        },
        'cover-1': 'var(--cover-1)',
        'cover-2': 'var(--cover-2)',
        'cover-3': 'var(--cover-3)',
        'cover-4': 'var(--cover-4)',
        'cover-5': 'var(--cover-5)',
        'cover-6': 'var(--cover-6)',
        'cover-7': 'var(--cover-7)',
        'cover-8': 'var(--cover-8)',
      },
      borderRadius: {
        sm: 'var(--radius-sm)',
        md: 'var(--radius-md)',
        lg: 'var(--radius-lg)',
        pill: 'var(--radius-pill)',
      },
    },
  },
  plugins: [],
}