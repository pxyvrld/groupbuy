import type { ReactNode } from 'react';
import { Link } from 'react-router';

import styles from './PlaceholderPage.module.css';

/** Screens of later stages: a heading, one sentence and a way back to the search. */
export function PlaceholderPage({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className={styles.page}>
      <h1 className={styles.title}>{title}</h1>
      <p className={styles.text}>{children}</p>
      <Link to="/campaigns" className={styles.back}>
        Wróć do kampanii w okolicy
      </Link>
    </section>
  );
}
