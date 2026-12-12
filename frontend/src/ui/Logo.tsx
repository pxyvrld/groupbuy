import styles from './Logo.module.css';
import { BODY_16, BODY_48, LAST_16, LAST_48, STEPS_16, STEPS_48 } from './logoGeometry';

/*
 * The mark: a price tag pointing left, punched near its point, with three steps going down from
 * left to right: the price falls as more people join. The tag is the same as on every current
 * price (PriceTag), so the logo and the prices speak one language. Own geometry on a 48-unit grid;
 * below 20 px a simplified 16-unit version without the hole keeps the steps on whole pixels.
 * Colours come from the theme tokens, so the mark follows the light and dark palette.
 */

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
