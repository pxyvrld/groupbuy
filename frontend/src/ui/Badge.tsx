import type { ReactNode } from 'react';

import styles from './Badge.module.css';

export type BadgeTone = 'neutral' | 'muted' | 'highlight' | 'accent' | 'success' | 'danger';

export function Badge({ tone, children }: { tone: BadgeTone; children: ReactNode }) {
  return <span className={`${styles.badge} ${styles[tone]}`}>{children}</span>;
}

/** "Płatność przy odbiorze" (D26, NFR08): on the card, in the map popup and in the details. */
export function PaymentBadge({ long = false }: { long?: boolean }) {
  return (
    <Badge tone="highlight">{long ? 'Płatność przy odbiorze · gotówka lub BLIK' : 'Płatność przy odbiorze'}</Badge>
  );
}
