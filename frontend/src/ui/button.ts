import styles from './Button.module.css';

export type ButtonVariant = 'primary' | 'accent' | 'secondary' | 'outline' | 'danger' | 'dangerSolid' | 'link';

interface ButtonStyle {
  size?: 'small' | 'medium' | 'large';
  block?: boolean;
  className?: string;
}

/** Class names of a button, for `<button>` and for links that look like one. */
export function buttonClass(
  variant: ButtonVariant,
  { size = 'medium', block = false, className }: ButtonStyle = {},
): string {
  return [styles.button, styles[variant], size !== 'medium' && styles[size], block && styles.block, className]
    .filter(Boolean)
    .join(' ');
}
