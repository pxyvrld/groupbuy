import { Search } from 'lucide-react';
import { useId } from 'react';

import type { Category, SortKey } from '../../api/types';
import { CATEGORIES, CATEGORY_LABELS } from '../../lib/categories';
import { SORT_LABELS } from '../../lib/sort';
import { RadiusControl } from './RadiusControl';
import styles from './Filters.module.css';

interface Props {
  q: string;
  onQ: (q: string) => void;
  sort: SortKey;
  onSort: (sort: SortKey) => void;
  category: Category | null;
  onCategory: (category: Category | null) => void;
  radiusKm: number;
  onRadius: (km: number) => void;
}

/** Search phrase, radius, sort order and category (UC04, UC05; parameters of D14). */
export function Filters({ q, onQ, sort, onSort, category, onCategory, radiusKm, onRadius }: Props) {
  const id = useId();

  return (
    <div className={styles.filters}>
      <div className={styles.search}>
        <label htmlFor={`${id}-q`} className="visually-hidden">
          Szukaj po nazwie
        </label>
        <Search size={20} aria-hidden="true" className={styles.searchIcon} />
        <input
          id={`${id}-q`}
          type="search"
          className={styles.searchInput}
          placeholder="Szukaj po nazwie, np. miód, kawa"
          value={q}
          onChange={(e) => onQ(e.target.value)}
          maxLength={150}
          enterKeyHint="search"
          autoComplete="off"
        />
      </div>

      <RadiusControl
        value={radiusKm}
        onChange={onRadius}
        between={
          <div className={styles.sortRow}>
            <label htmlFor={`${id}-sort`} className={styles.sortLabel}>
              Sortuj
            </label>
            <select
              id={`${id}-sort`}
              className={styles.select}
              value={sort}
              onChange={(e) => onSort(e.target.value as SortKey)}
            >
              {(Object.keys(SORT_LABELS) as SortKey[]).map((key) => (
                <option key={key} value={key}>
                  {SORT_LABELS[key]}
                </option>
              ))}
            </select>
          </div>
        }
      />

      <div className={styles.categories} role="group" aria-label="Kategoria">
        <button type="button" className={styles.chip} aria-pressed={category === null} onClick={() => onCategory(null)}>
          Wszystkie
        </button>
        {CATEGORIES.map((c) => (
          <button
            key={c}
            type="button"
            className={styles.chip}
            aria-pressed={category === c}
            onClick={() => onCategory(category === c ? null : c)}
          >
            {CATEGORY_LABELS[c]}
          </button>
        ))}
      </div>
    </div>
  );
}
