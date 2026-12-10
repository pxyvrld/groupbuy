import { useId, type CSSProperties, type ReactNode } from 'react';

import { formatRadius } from '../../lib/format';
import { RADIUS_MAX, RADIUS_MIN, RADIUS_PRESETS, RADIUS_STEP } from '../../lib/radius';
import styles from './RadiusControl.module.css';

interface Props {
  value: number;
  onChange: (km: number) => void;
  /** Wide buttons in the location dialog, compact ones in the side panel. */
  layout?: 'panel' | 'sheet';
  /** Rendered between the quick options and the slider (the sort select in the panel). */
  between?: ReactNode;
}

/** Quick radius options 1, 5, 20 km and a 0.5–50 km slider (D27). */
export function RadiusControl({ value, onChange, layout = 'panel', between }: Props) {
  const id = useId();
  const fill = ((value - RADIUS_MIN) / (RADIUS_MAX - RADIUS_MIN)) * 100;

  return (
    <div className={`${styles.root} ${layout === 'sheet' ? styles.sheet : ''}`}>
      <div className={styles.presetsRow} role="group" aria-labelledby={`${id}-label`}>
        <span id={`${id}-label`} className={styles.label}>
          Promień
        </span>
        <div className={styles.presets}>
          {RADIUS_PRESETS.map((km) => (
            <button
              key={km}
              type="button"
              className={styles.preset}
              aria-pressed={value === km}
              onClick={() => onChange(km)}
            >
              {formatRadius(km)}
            </button>
          ))}
        </div>
      </div>

      {between}

      <div className={styles.sliderRow}>
        <span className={styles.bound} aria-hidden="true">
          {layout === 'sheet' ? '0,5' : formatRadius(RADIUS_MIN)}
        </span>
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
        <span className={styles.bound} aria-hidden="true">
          {formatRadius(RADIUS_MAX)}
        </span>
        <output htmlFor={`${id}-slider`} className={styles.value}>
          {formatRadius(value)}
        </output>
      </div>
    </div>
  );
}
