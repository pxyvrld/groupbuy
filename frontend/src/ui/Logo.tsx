import styles from './Logo.module.css';

/*
 * The mark: a price tag pointing left, punched near its point, with three steps going down from
 * left to right: the price falls as more people join. The tag is the same as on every current
 * price (PriceTag), so the logo and the prices speak one language. Own geometry on a 48-unit grid;
 * below 20 px a simplified 16-unit version without the hole keeps the steps on whole pixels.
 * Colours come from the theme tokens, so the mark follows the light and dark palette.
 */

/** Tag body with the hole cut out (even-odd), 48-unit grid: point at (3, 24), body to x 46, y 8–40. */
const BODY_48 =
  'M18.5 8H42a4 4 0 0 1 4 4V36a4 4 0 0 1-4 4H18.5Q17 40 16 38.87L4.32 25.51Q3 24 4.32 22.49L16 9.13Q17 8 18.5 8Z' +
  'M9 24a3 3 0 1 0 6 0a3 3 0 1 0-6 0Z';
/** Two steps in the highlight colour on a common base at y 34, 7 units wide, tops at 14 and 20. */
const STEPS_48 = 'M19 14H26V20H33V34H19Z';
/** The last, lowest step: the price people get by buying together. */
const LAST_48 = { x: 33, y: 26, width: 7, height: 8 };

const BODY_16 = 'M6 3H14a1 1 0 0 1 1 1V12a1 1 0 0 1-1 1H6L1 8Z';
const STEPS_16 = 'M7 5H9V7H11V11H7Z';
const LAST_16 = { x: 11, y: 9, width: 2, height: 2 };

export function LogoMark({ size = 40, simplified = size <= 20 }: { size?: number; simplified?: boolean }) {
  return simplified ? (
    <svg className={styles.mark} width={size} height={size} viewBox="0 0 16 16" aria-hidden="true" focusable="false">
      <path className={styles.body} d={BODY_16} />
      <path className={styles.step} d={STEPS_16} />
      <rect className={`${styles.last} ${styles.lastSmall}`} {...LAST_16} />
    </svg>
  ) : (
    <svg className={styles.mark} width={size} height={size} viewBox="0 0 48 48" aria-hidden="true" focusable="false">
      <path className={styles.body} d={BODY_48} fillRule="evenodd" />
      <path className={styles.step} d={STEPS_48} />
      <rect className={styles.last} {...LAST_48} />
    </svg>
  );
}

const SIZES = { sm: 32, md: 40, lg: 56 } as const;

/**
 * The mark with the "groupbuy" wordmark; the accessible name comes from the link around it.
 * `wordmark="wide"` shows the word only from 1024 px, where the header has room for it.
 */
export function Logo({ size = 'md', wordmark = true }: { size?: keyof typeof SIZES; wordmark?: boolean | 'wide' }) {
  return (
    <span className={`${styles.logo} ${styles[size]}`}>
      <LogoMark size={SIZES[size]} />
      {wordmark && (
        <span className={wordmark === 'wide' ? `${styles.wordmark} ${styles.wideOnly}` : styles.wordmark}>groupbuy</span>
      )}
    </span>
  );
}
