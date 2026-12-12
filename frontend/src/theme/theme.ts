import { useSyncExternalStore } from 'react';

/**
 * Colour theme: the user's choice in localStorage, otherwise the system setting
 * (`prefers-color-scheme`). index.html applies it before the first paint; this module keeps
 * `<html data-theme>` in step afterwards.
 */

export type Theme = 'light' | 'dark';

const STORAGE_KEY = 'groupbuy.theme';
const CHANGE_EVENT = 'groupbuy:theme-change';
const darkQuery = () => window.matchMedia('(prefers-color-scheme: dark)');

function storedTheme(): Theme | null {
  try {
    const value = localStorage.getItem(STORAGE_KEY);
    return value === 'light' || value === 'dark' ? value : null;
  } catch {
    return null;
  }
}

export function currentTheme(): Theme {
  return storedTheme() ?? (darkQuery().matches ? 'dark' : 'light');
}

/** Background of each theme (tokens.css), for the browser bar (`<meta name="theme-color">`). */
const BAR_COLOURS: Record<Theme, string> = { light: '#FAF8F3', dark: '#241D17' };

function show(theme: Theme): void {
  document.documentElement.dataset.theme = theme;
  document.querySelectorAll('meta[name="theme-color"]').forEach((meta) => meta.setAttribute('content', BAR_COLOURS[theme]));
}

function apply(): void {
  show(currentTheme());
}

export function setTheme(theme: Theme): void {
  try {
    localStorage.setItem(STORAGE_KEY, theme);
  } catch {
    // Not saved: the choice lasts until the page is reloaded.
    show(theme);
    window.dispatchEvent(new Event(CHANGE_EVENT));
    return;
  }
  apply();
  window.dispatchEvent(new Event(CHANGE_EVENT));
}

function subscribe(onChange: () => void) {
  const query = darkQuery();
  const handler = () => {
    apply();
    onChange();
  };
  query.addEventListener('change', handler);
  window.addEventListener(CHANGE_EVENT, onChange);
  window.addEventListener('storage', handler);
  return () => {
    query.removeEventListener('change', handler);
    window.removeEventListener(CHANGE_EVENT, onChange);
    window.removeEventListener('storage', handler);
  };
}

function snapshot(): Theme {
  return (document.documentElement.dataset.theme as Theme | undefined) ?? currentTheme();
}

export function useTheme(): [Theme, () => void] {
  const theme = useSyncExternalStore(subscribe, snapshot, () => 'light' as Theme);
  return [theme, () => setTheme(theme === 'dark' ? 'light' : 'dark')];
}
