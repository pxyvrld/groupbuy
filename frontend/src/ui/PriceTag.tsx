import type { ReactNode } from 'react';

import { splitPrice } from '../lib/format';
import { tagClass, tagCurrencyClass, tagUnitClass, type TagStyle } from './tag';

/** A price with its currency set apart from the figure, also outside a tag (the steps chart). */
export function Amount({ text }: { text: string }) {
  const [amount, currency] = splitPrice(text);
  return (
    <>
      {amount}
      {currency && <span className={tagCurrencyClass}>{currency}</span>}
    </>
  );
}

/** The current price on a tag: on the card, the map, the details and the organizer's panel. */
export function PriceTag({ children, unit, ...style }: TagStyle & { children: ReactNode; unit?: string }) {
  return (
    <span className={tagClass(style)}>
      <span>{typeof children === 'string' ? <Amount text={children} /> : children}</span>
      {unit && <span className={tagUnitClass}>{unit}</span>}
    </span>
  );
}
