/** Grouping of map pins whose labels would cover each other at the current zoom. */

export interface ScreenPoint {
  x: number;
  y: number;
}

/**
 * Greedy grouping in input order: an item joins the first group whose first item is closer than
 * `box` on both axes (the size of a price label in pixels), otherwise it starts a new group.
 */
export function groupOverlapping<T>(items: readonly T[], at: (item: T) => ScreenPoint, box: { width: number; height: number }): T[][] {
  const groups: { origin: ScreenPoint; items: T[] }[] = [];
  for (const item of items) {
    const p = at(item);
    const group = groups.find((g) => Math.abs(g.origin.x - p.x) < box.width && Math.abs(g.origin.y - p.y) < box.height);
    if (group) {
      group.items.push(item);
    } else {
      groups.push({ origin: p, items: [item] });
    }
  }
  return groups.map((g) => g.items);
}
