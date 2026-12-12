import { CircleAlert, CircleCheck, Info } from 'lucide-react';
import type { ReactNode } from 'react';

import styles from './Notice.module.css';

interface Props {
  /** A picture over the title, for an empty state (ui/Illustration). */
  illustration?: ReactNode;
  title: ReactNode;
  children?: ReactNode;
  actions?: ReactNode;
  role?: 'alert' | 'status';
}

/** Empty or error state of a screen or a list: what happened and what to do next. */
export function Notice({ illustration, title, children, actions, role }: Props) {
  return (
    <div className={styles.notice} role={role}>
      {illustration}
      <p className={styles.title}>{title}</p>
      {children}
      {actions && <div className={styles.actions}>{actions}</div>}
    </div>
  );
}

const ICONS = { error: CircleAlert, info: Info, success: CircleCheck };

/** A short message by an action: its error, or the confirmation of what changed. */
export function InlineMessage({ tone, children }: { tone: 'error' | 'info' | 'success'; children: ReactNode }) {
  const Icon = ICONS[tone];
  return (
    <div className={`${styles.inline} ${styles[tone]}`} role={tone === 'error' ? 'alert' : 'status'}>
      <Icon size={18} aria-hidden="true" />
      <div className={styles.inlineBody}>{children}</div>
    </div>
  );
}
