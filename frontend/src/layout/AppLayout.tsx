import { Outlet } from 'react-router';

import { LocationDialog } from '../location/LocationDialog';
import { BottomNav } from './BottomNav';
import { Header } from './Header';
import styles from './AppLayout.module.css';

export function AppLayout() {
  return (
    <div className={styles.app}>
      <Header />
      <main className={styles.main}>
        <Outlet />
      </main>
      <BottomNav />
      <LocationDialog />
    </div>
  );
}
