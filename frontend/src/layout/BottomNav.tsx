import { Map as MapIcon, Moon, Plus, ShoppingBag, Sun, UserRound } from 'lucide-react';
import { Link, NavLink } from 'react-router';

import { useToken } from '../api/auth';
import { useTheme } from '../theme/theme';
import styles from './BottomNav.module.css';

const itemClass = ({ isActive }: { isActive: boolean }) => (isActive ? `${styles.item} ${styles.active}` : styles.item);

/** Phone navigation (mockup mobile-map): map, my campaigns, create, theme, account. */
export function BottomNav() {
  const [theme, toggleTheme] = useTheme();
  const token = useToken();

  return (
    <nav className={styles.nav} aria-label="Główna nawigacja">
      <NavLink to="/campaigns" className={itemClass}>
        <MapIcon size={24} aria-hidden="true" />
        Mapa
      </NavLink>
      <NavLink to="/dashboard" className={itemClass}>
        <ShoppingBag size={24} aria-hidden="true" />
        Moje
      </NavLink>
      <Link to="/create" className={styles.create} aria-label="Utwórz kampanię">
        <Plus size={28} strokeWidth={2.4} aria-hidden="true" />
      </Link>
      <button type="button" className={styles.item} onClick={toggleTheme} aria-label={theme === 'dark' ? 'Włącz jasny motyw' : 'Włącz ciemny motyw'}>
        {theme === 'dark' ? <Sun size={24} aria-hidden="true" /> : <Moon size={24} aria-hidden="true" />}
        Motyw
      </button>
      <NavLink to={token ? '/dashboard' : '/login'} end className={({ isActive }) => itemClass({ isActive: isActive && !token })}>
        <UserRound size={24} aria-hidden="true" />
        Konto
      </NavLink>
    </nav>
  );
}
