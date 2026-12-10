import { cloneElement, isValidElement, useId, type ReactElement, type ReactNode } from 'react';

import styles from './Field.module.css';

interface Props {
  label: ReactNode;
  /** One input, select or text area; it gets the id and the ARIA attributes of the field. */
  children: ReactElement<Record<string, unknown>>;
  hint?: ReactNode;
  error?: string;
  className?: string;
}

/** A labelled form field with an optional hint and error message, linked for screen readers. */
export function Field({ label, children, hint, error, className }: Props) {
  const id = useId();
  const hintId = `${id}-hint`;
  const errorId = `${id}-error`;
  const describedBy = [hint && hintId, error && errorId].filter(Boolean).join(' ') || undefined;

  return (
    <div className={className ? `${styles.field} ${className}` : styles.field}>
      <label htmlFor={id} className={styles.label}>
        {label}
      </label>
      {isValidElement(children)
        ? cloneElement(children, { id, 'aria-invalid': error ? true : undefined, 'aria-describedby': describedBy })
        : children}
      {hint && (
        <p id={hintId} className={styles.hint}>
          {hint}
        </p>
      )}
      {error && (
        <p id={errorId} className={styles.error}>
          {error}
        </p>
      )}
    </div>
  );
}

/** An error under a group of fields (e.g. a row of price tiers). */
export function FieldError({ children, id }: { children?: string; id?: string }) {
  if (!children) return null;
  return (
    <p id={id} className={styles.error}>
      {children}
    </p>
  );
}
