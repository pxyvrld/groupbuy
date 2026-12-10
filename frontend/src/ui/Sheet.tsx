import { X } from 'lucide-react';
import { useEffect, useId, useRef, type ReactNode } from 'react';

import styles from './Sheet.module.css';

interface Props {
  open: boolean;
  onClose: () => void;
  title: string;
  children: ReactNode;
  /** Stays below the scrolling part, e.g. a short note. */
  footer?: ReactNode;
}

/**
 * Modal built on `<dialog>` (focus trap, Esc and the backdrop come from the browser): a bottom
 * sheet on the phone, a centred dialog on wider screens. Only the middle part scrolls, and only
 * when the window is too low for the whole content.
 */
export function Sheet({ open, onClose, title, children, footer }: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      ref={ref}
      className={styles.dialog}
      aria-labelledby={titleId}
      onClose={onClose}
      onClick={(e) => {
        // A click on the backdrop (outside the sheet) closes it.
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className={styles.header}>
        <div className={styles.handle} aria-hidden="true" />
        <div className={styles.titleRow}>
          <h2 id={titleId} className={styles.title}>
            {title}
          </h2>
          <button type="button" className={styles.close} onClick={onClose} aria-label="Zamknij">
            <X size={22} aria-hidden="true" />
          </button>
        </div>
      </div>
      <div className={styles.body}>{children}</div>
      {footer && <div className={styles.footer}>{footer}</div>}
    </dialog>
  );
}
