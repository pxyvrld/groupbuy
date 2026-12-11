import { Banknote } from 'lucide-react';
import type { ReactNode } from 'react';

import styles from './Badge.module.css';

/** `status`: a state without a judgement (open, active); `neutral`: a category, with no dot. */
export type BadgeTone = 'neutral' | 'status' | 'muted' | 'success' | 'danger';

export function Badge({ tone, children }: { tone: BadgeTone; children: ReactNode }) {
  return <span className={tone === 'status' ? styles.badge : `${styles.badge} ${styles[tone]}`}>{children}</span>;
}

/** "Płatność przy odbiorze" (D26, NFR08): on the card, in the map popup and in the details. */
export function PaymentBadge({ long = false }: { long?: boolean }) {
  return (
    <span className={styles.payment}>
      <Banknote size={16} aria-hidden="true" />
      {long ? 'Płatność przy odbiorze, gotówką lub BLIK' : 'Płatność przy odbiorze'}
    </span>
  );
}
