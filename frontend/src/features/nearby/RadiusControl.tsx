import { useId, type CSSProperties } from 'react';

import { formatRadius } from '../../lib/format';
import { RADIUS_MAX, RADIUS_MIN, RADIUS_PRESETS, RADIUS_STEP } from '../../lib/radius';
import styles from './RadiusControl.module.css';

interface Props {
  value: number;
  onChange: (km: number) => void;
  /** One row in the side panel; label, wide buttons and the slider in rows in the location dialog. */
  layout?: 'panel' | 'sheet';
}

/** Quick radius options 1, 5, 20 km and a 0.5–50 km slider (D27). */
export function RadiusControl({ value, onChange, layout = 'panel' }: Props) {
  const id = useId();
  const fill = ((value - RADIUS_MIN) / (RADIUS_MAX - RADIUS_MIN)) * 100;
  const sheet = layout === 'sheet';

  const output = (
    <output htmlFor={`${id}-slider`} className={`${styles.value} num`}>
      {formatRadius(value)}
    </output>
  );

  return (
    <div className={`${styles.root} ${sheet ? styles.sheet : ''}`}>
      <div className={styles.head}>
        <span id={`${id}-label`} className={styles.label}>
          Promień
        </span>
        {sheet && output}
      </div>

      <div className={styles.presets} role="group" aria-labelledby={`${id}-label`}>
        {RADIUS_PRESETS.map((km) => (
          <button
            key={km}
            type="button"
            className={`${styles.preset} num`}
            aria-pressed={value === km}
            onClick={() => onChange(km)}
          >
            {formatRadius(km)}
          </button>
        ))}
      </div>

      <div className={styles.sliderRow}>
        {sheet && (
          <span className={`${styles.bound} num`} aria-hidden="true">
            {formatRadius(RADIUS_MIN)}
          </span>
        )}
        <input
          id={`${id}-slider`}
          className={styles.slider}
          type="range"
          min={RADIUS_MIN}
          max={RADIUS_MAX}
          step={RADIUS_STEP}
          value={value}
          onChange={(e) => onChange(Number(e.target.value))}
          aria-label="Promień wyszukiwania"
          aria-valuetext={formatRadius(value)}
          style={{ '--fill': `${fill}%` } as CSSProperties}
        />
        {sheet ? (
          <span className={`${styles.bound} num`} aria-hidden="true">
            {formatRadius(RADIUS_MAX)}
          </span>
        ) : (
          output
        )}
      </div>
    </div>
  );
}
