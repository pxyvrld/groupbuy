import { Outlet } from 'react-router';

import { useFinishLogout } from '../auth/useLogout';
import { LocationDialog } from '../location/LocationDialog';
import { BottomNav } from './BottomNav';
import { Header } from './Header';
import { SiteFooter } from './SiteFooter';
import styles from './AppLayout.module.css';

export function AppLayout() {
  useFinishLogout();
  return (
    <div className={styles.app}>
      <Header />
      <main className={styles.main}>
        <Outlet />
        <SiteFooter className={styles.footer} />
      </main>
      <BottomNav />
      <LocationDialog />
    </div>
  );
}
