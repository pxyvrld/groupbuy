/** Whether a guest folded "Jak to działa" away; kept in localStorage, like the theme. */

const STORAGE_KEY = 'groupbuy.howItWorks';

type Store = Pick<Storage, 'getItem' | 'setItem'>;

function defaultStore(): Store | null {
  try {
    return window.localStorage;
  } catch {
    return null;
  }
}

export function readCollapsed(store: Store | null = defaultStore()): boolean {
  try {
    return store?.getItem(STORAGE_KEY) === 'collapsed';
  } catch {
    return false;
  }
}

export function writeCollapsed(collapsed: boolean, store: Store | null = defaultStore()): void {
  try {
    store?.setItem(STORAGE_KEY, collapsed ? 'collapsed' : 'open');
  } catch {
    // Not saved: the choice lasts until the page is reloaded.
  }
}
