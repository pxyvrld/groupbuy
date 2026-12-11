import { LogOut, MapPin, Moon, Plus, ShoppingBag, Sun } from 'lucide-react';
import { useEffect, useId, useRef, useState } from 'react';
import { Link, NavLink, useMatch } from 'react-router';

import { useMe } from '../api/auth';
import { useLogout } from '../auth/useLogout';
import type { User } from '../api/types';
import { initials } from '../lib/initials';
import { ApproximateNotice } from '../location/ApproximateNotice';
import { useLocationChoice } from '../location/LocationContext';
import { useTheme } from '../theme/theme';
import styles from './Header.module.css';

export function Logo() {
  return (
    <Link to="/campaigns" className={styles.logo} aria-label="groupbuy, strona główna">
      <span className={styles.logoTile} aria-hidden="true">
        <ShoppingBag size={20} />
      </span>
      <span className={styles.logoText}>groupbuy</span>
    </Link>
  );
}

function ThemeButton() {
  const [theme, toggleTheme] = useTheme();
  return (
    <button
      type="button"
      className={styles.iconButton}
      onClick={toggleTheme}
      aria-label={theme === 'dark' ? 'Włącz jasny motyw' : 'Włącz ciemny motyw'}
      title={theme === 'dark' ? 'Jasny motyw' : 'Ciemny motyw'}
    >
      {theme === 'dark' ? <Sun size={18} aria-hidden="true" /> : <Moon size={18} aria-hidden="true" />}
    </button>
  );
}

/** The avatar opens a short menu: the user's campaigns and logging out (FR02). */
function AccountMenu({ user }: { user: User }) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const menuId = useId();
  const logout = useLogout();

  useEffect(() => {
    if (!open) return;
    const onPointer = (e: PointerEvent) => {
      if (!ref.current?.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOpen(false);
    };
    document.addEventListener('pointerdown', onPointer);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('pointerdown', onPointer);
      document.removeEventListener('keydown', onKey);
    };
  }, [open]);

  return (
    <div ref={ref} className={styles.account}>
      <button
        type="button"
        className={styles.avatar}
        aria-label={`Konto: ${user.displayName}`}
        aria-expanded={open}
        aria-controls={menuId}
        title={user.displayName}
        onClick={() => setOpen((v) => !v)}
      >
        {initials(user.displayName)}
      </button>
      {open && (
        <div id={menuId} className={styles.menu}>
          <p className={styles.menuName}>{user.displayName}</p>
          <p className={styles.menuEmail}>{user.email}</p>
          <Link to="/dashboard" className={styles.menuItem} onClick={() => setOpen(false)}>
            <ShoppingBag size={16} aria-hidden="true" />
            Moje kampanie
          </Link>
          <button
            type="button"
            className={styles.menuItem}
            onClick={() => {
              setOpen(false);
              logout();
            }}
          >
            <LogOut size={16} aria-hidden="true" />
            Wyloguj się
          </button>
        </div>
      )}
    </div>
  );
}

/** The campaign form has a quiet header without navigation (mockup desktop-create-campaign). */
function FormHeader({ cancelTo }: { cancelTo: string }) {
  return (
    <header className={styles.header}>
      <Logo />
      <div className={styles.actions}>
        <ThemeButton />
        <Link to={cancelTo} className={styles.cancel}>
          Anuluj
        </Link>
      </div>
    </header>
  );
}

export function Header() {
  const { place, openDialog } = useLocationChoice();
  const me = useMe();
  const creating = useMatch('/create');
  const editing = useMatch('/campaign/:id/edit');
  const details = useMatch('/campaign/:id');

  if (creating) {
    return <FormHeader cancelTo="/campaigns" />;
  }
  if (editing) {
    return <FormHeader cancelTo={`/campaign/${editing.params.id}`} />;
  }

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
            <MapPin size={18} aria-hidden="true" />
            <span className={styles.locationLabel}>{place ? place.label : 'Wybierz lokalizację'}</span>
            {place && <span className={styles.change}>· zmień</span>}
          </button>
          <ApproximateNotice variant="floating" />
        </div>

        <ThemeButton />

        <Link to="/create" className={details ? `${styles.create} ${styles.createQuiet}` : styles.create}>
          <Plus size={18} aria-hidden="true" />
          <span className={styles.createLabel}>Utwórz kampanię</span>
        </Link>

        {me.data ? (
          <AccountMenu user={me.data} />
        ) : (
          <Link to="/login" className={styles.login}>
            Zaloguj się
          </Link>
        )}
      </div>
    </header>
  );
}
