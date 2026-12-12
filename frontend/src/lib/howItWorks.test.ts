import { describe, expect, it } from 'vitest';

import { readCollapsed, writeCollapsed } from './howItWorks';

function memoryStore() {
  const data = new Map<string, string>();
  return {
    getItem: (key: string) => data.get(key) ?? null,
    setItem: (key: string, value: string) => void data.set(key, value),
  };
}

describe('how it works: folded state', () => {
  it('is open until folded, and remembers the choice', () => {
    const store = memoryStore();
    expect(readCollapsed(store)).toBe(false);
    writeCollapsed(true, store);
    expect(readCollapsed(store)).toBe(true);
    writeCollapsed(false, store);
    expect(readCollapsed(store)).toBe(false);
  });

  it('stays open when storage is missing or throws', () => {
    expect(readCollapsed(null)).toBe(false);
    const broken = {
      getItem: () => {
        throw new Error('blocked');
      },
      setItem: () => {
        throw new Error('blocked');
      },
    };
    expect(readCollapsed(broken)).toBe(false);
    expect(() => writeCollapsed(true, broken)).not.toThrow();
  });
});
