import { ChevronDown, HandCoins, MapPin, Users } from 'lucide-react';
import { useId, useState } from 'react';

import { readCollapsed, writeCollapsed } from '../../lib/howItWorks';
import styles from './HowItWorks.module.css';

const STEPS = [
  { Icon: MapPin, title: 'Wybierz okolicę', text: 'Pokażemy kampanie z odbiorem niedaleko.' },
  { Icon: Users, title: 'Dołącz', text: 'Im więcej osób, tym niższa cena dla wszystkich.' },
  { Icon: HandCoins, title: 'Odbierz i zapłać na miejscu', text: 'Gotówką albo BLIK-iem, u organizatora.' },
];

/** Three steps for a guest over the list; folded away for good with one press. */
export function HowItWorks() {
  const [collapsed, setCollapsed] = useState(readCollapsed);
  const id = useId();

  const toggle = () => {
    setCollapsed(!collapsed);
    writeCollapsed(!collapsed);
  };

  return (
    <section className={styles.how} aria-labelledby={`${id}-title`} data-collapsed={collapsed || undefined}>
      <div className={styles.head}>
        <h2 id={`${id}-title`} className={styles.title}>
          Jak to działa
        </h2>
        <button
          type="button"
          className={styles.toggle}
          aria-expanded={!collapsed}
          aria-controls={`${id}-steps`}
          onClick={toggle}
        >
          {collapsed ? 'Pokaż' : 'Zwiń'}
          <ChevronDown size={16} aria-hidden="true" className={styles.chevron} />
        </button>
      </div>
      <ol id={`${id}-steps`} className={styles.steps} hidden={collapsed}>
        {STEPS.map(({ Icon, title, text }, i) => (
          <li key={title} className={styles.step}>
            <span className={styles.icon} aria-hidden="true">
              <Icon size={18} />
            </span>
            <p className={styles.stepTitle}>
              <span className={`${styles.number} num`}>{i + 1}.</span> {title}
            </p>
            <p className={styles.stepText}>{text}</p>
          </li>
        ))}
      </ol>
    </section>
  );
}
