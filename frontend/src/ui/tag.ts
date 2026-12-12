import { splitPrice } from '../lib/format';
import styles from './PriceTag.module.css';

/** `highlight`: a current price; `strong`: the one picked out on the map. */
export type TagTone = 'highlight' | 'strong';
export type TagSize = 'sm' | 'md' | 'lg';

export interface TagStyle {
  tone?: TagTone;
  size?: TagSize;
  /** Raised over the map, with a shadow. */
  float?: boolean;
  className?: string;
}

/** Class names of a price tag, also for HTML strings (map pins). */
export function tagClass({ tone = 'highlight', size = 'sm', float = false, className }: TagStyle = {}): string {
  return [
    styles.tag,
    tone === 'strong' && styles.strong,
    size !== 'sm' && styles[size],
    float && styles.float,
    className,
  ]
    .filter(Boolean)
    .join(' ');
}

export const tagUnitClass = styles.unit!;
export const tagCountClass = styles.count!;
export const tagCurrencyClass = styles.currency!;

/** The label of a tag as HTML, for map pins (the text is escaped by the caller). */
export function tagLabelHtml(escaped: string): string {
  const [amount, currency] = splitPrice(escaped);
  return currency ? `${amount}<span class="${tagCurrencyClass}">${currency}</span>` : amount;
}
