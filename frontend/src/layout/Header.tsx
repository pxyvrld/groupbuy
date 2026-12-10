import { MapPin, Moon, Plus, ShoppingBag, Sun } from 'lucide-react';
import { Link, NavLink } from 'react-router';

import { useMe } from '../api/auth';
import { ApproximateNotice } from '../location/ApproximateNotice';
import { useLocationChoice } from '../location/LocationContext';
import { useTheme } from '../theme/theme';
import styles from './Header.module.css';

function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  const letters = parts.length > 1 ? parts[0]![0]! + parts[parts.length - 1]![0]! : (parts[0] ?? '?').slice(0, 2);
  return letters.toUpperCase();
}

export function Logo() {
  return (
    <Link to="/campaigns" className={styles.logo} aria-label="groupbuy, strona główna">
      <span className={styles.logoTile} aria-hidden="true">
        <ShoppingBag size={20} strokeWidth={2.2} />
      </span>
      <span className={styles.logoText}>groupbuy</span>
    </Link>
  );
}

export function Header() {
  const { place, openDialog } = useLocationChoice();
  const [theme, toggleTheme] = useTheme();
  const me = useMe();

  return (
    <header className={styles.header}>
      <Logo />

      <nav className={styles.nav} aria-label="Główna nawigacja">
        <NavLink to="/campaigns" className={({ isActive }) => (isActive ? `${styles.navLink} ${styles.active}` : styles.navLink)}>
          Kampanie w okolicy
        </NavLink>
        <NavLink to="/dashboard" className={({ isActive }) => (isActive ? `${styles.navLink} ${styles.active}` : styles.navLink)}>
          Moje kampanie
        </NavLink>
      </nav>

      <div className={styles.actions}>
        <div className={styles.locationWrap}>
          <button type="button" className={styles.locationButton} onClick={openDialog}>
            <MapPin size={20} aria-hidden="true" />
            <span className={styles.locationLabel}>{place ? place.label : 'Wybierz lokalizację'}</span>
            {place && <span className={styles.change}>· zmień</span>}
          </button>
          <ApproximateNotice variant="floating" />
        </div>

        <button
          type="button"
          className={styles.iconButton}
          onClick={toggleTheme}
          aria-label={theme === 'dark' ? 'Włącz jasny motyw' : 'Włącz ciemny motyw'}
          title={theme === 'dark' ? 'Jasny motyw' : 'Ciemny motyw'}
        >
          {theme === 'dark' ? <Sun size={20} aria-hidden="true" /> : <Moon size={20} aria-hidden="true" />}
        </button>

        <Link to="/create" className={styles.create}>
          <Plus size={20} strokeWidth={2.4} aria-hidden="true" />
          <span className={styles.createLabel}>Utwórz kampanię</span>
        </Link>

        {me.data ? (
          <Link to="/dashboard" className={styles.avatar} aria-label={`Konto: ${me.data.displayName}`} title={me.data.displayName}>
            {initials(me.data.displayName)}
          </Link>
        ) : (
          <Link to="/login" className={styles.login}>
            Zaloguj się
          </Link>
        )}
      </div>
    </header>
  );
}
