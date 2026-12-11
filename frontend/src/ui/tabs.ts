import styles from './Tabs.module.css';

/** Classes of the segmented tabs: the list and each tab (`aria-selected` or `aria-current` marks the chosen one). */
export function tabsClass(block = false): string {
  return block ? `${styles.tabs} ${styles.block}` : styles.tabs!;
}

export const tabClass = styles.tab!;

/** The number of items after a tab's name. */
export const tabCountClass = styles.count!;
