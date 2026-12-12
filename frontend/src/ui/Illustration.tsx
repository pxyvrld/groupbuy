import type { ReactNode } from 'react';

import styles from './Illustration.module.css';
import { BODY_48, LAST_48, STAIRS_48, STEPS_48 } from './logoGeometry';

export type IllustrationKind = 'nearby' | 'participations' | 'organizing' | 'notFound';

/** The tag of the logo, 1.6 times larger, centred at (80, 58) of the 160 × 112 picture. */
const TAG = 'translate(40.8 19.6) scale(1.6)';

function Steps() {
  return (
    <>
      <path className={styles.step} d={STEPS_48} />
      <rect className={styles.last} {...LAST_48} />
    </>
  );
}

const PICTURES: Record<IllustrationKind, ReactNode> = {
  // An empty search circle around the chosen place, a tag drawn only in outline: room for a campaign.
  nearby: (
    <>
      <circle className={styles.radius} cx="80" cy="56" r="50" />
      <circle className={styles.halo} cx="62" cy="70" r="10" />
      <circle className={styles.dot} cx="62" cy="70" r="4.5" />
      <path className={styles.ghost} d={BODY_48} transform="translate(68 20) scale(1.15)" fillRule="evenodd" />
    </>
  ),
  // The tag with its steps still to be climbed: no participation yet.
  participations: (
    <g transform={TAG}>
      <path className={styles.body} d={BODY_48} fillRule="evenodd" />
      <path className={styles.stairsOutline} d={STAIRS_48} />
    </g>
  ),
  // The tag with a plus where the steps go: a campaign to set up.
  organizing: (
    <g transform={TAG}>
      <path className={styles.body} d={BODY_48} fillRule="evenodd" />
      <path className={styles.plus} d="M27.5 16H32.5V21.5H38V26.5H32.5V32H27.5V26.5H22V21.5H27.5Z" />
    </g>
  ),
  // A tag turned the wrong way, hanging loose on its string.
  notFound: (
    <>
      <path className={styles.string} d="M100 2C98 20 104 36 99.4 53" />
      <g transform="translate(80 58) rotate(-14) scale(-1.6 1.6) translate(-24.5 -24)">
        <path className={styles.body} d={BODY_48} fillRule="evenodd" />
        <Steps />
      </g>
    </>
  ),
};

/** A small picture for an empty state, drawn from the logo's tag in the theme colours. */
export function Illustration({ kind }: { kind: IllustrationKind }) {
  return (
    <svg className={styles.picture} viewBox="0 0 160 112" width="160" height="112" aria-hidden="true" focusable="false">
      {PICTURES[kind]}
    </svg>
  );
}
