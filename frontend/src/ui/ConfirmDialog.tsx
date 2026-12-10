import type { ReactNode } from 'react';

import { buttonClass } from './button';
import { InlineMessage } from './Notice';
import { Sheet } from './Sheet';
import styles from './ConfirmDialog.module.css';

interface Props {
  open: boolean;
  onClose: () => void;
  title: string;
  children: ReactNode;
  /** Names the action, the same words as the button that opened the dialog. */
  confirmLabel: string;
  onConfirm: () => void;
  pending: boolean;
  /** The failed attempt, shown inside the dialog. */
  error?: string | null;
  destructive?: boolean;
}

/** Asks before an action that cannot be undone (cancelling or completing a campaign). */
export function ConfirmDialog({
  open,
  onClose,
  title,
  children,
  confirmLabel,
  onConfirm,
  pending,
  error,
  destructive,
}: Props) {
  return (
    <Sheet
      open={open}
      onClose={onClose}
      title={title}
      footer={
        <div className={styles.actions}>
          <button type="button" className={buttonClass('secondary')} onClick={onClose} disabled={pending}>
            Wróć
          </button>
          <button
            type="button"
            className={buttonClass(destructive ? 'dangerSolid' : 'accent')}
            onClick={onConfirm}
            disabled={pending}
          >
            {pending ? 'Chwileczkę…' : confirmLabel}
          </button>
        </div>
      }
    >
      <div className={styles.text}>{children}</div>
      {error && <InlineMessage tone="error">{error}</InlineMessage>}
    </Sheet>
  );
}
