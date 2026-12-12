import { Link } from 'react-router';

import { Logo } from '../ui/Logo';
import styles from './SiteFooter.module.css';

/** A quiet end of the page: the logo and what the service is, in one line. Not on the map. */
export function SiteFooter({ className }: { className?: string }) {
  return (
    <footer className={className ? `${styles.footer} ${className}` : styles.footer}>
      <Link to="/campaigns" className={styles.home} aria-label="groupbuy, kampanie w okolicy">
        <Logo size="sm" />
      </Link>
      <p className={styles.text}>Zakupy grupowe w okolicy. Płacisz organizatorowi przy odbiorze.</p>
    </footer>
  );
}
