/*
 * Geometry of the mark (Logo.tsx), shared with the illustrations: a price tag pointing left,
 * punched near its point, with three steps going down from left to right.
 */

/** Tag body with the hole cut out (even-odd), 48-unit grid: point at (3, 24), body to x 46, y 8–40. */
export const BODY_48 =
  'M18.5 8H42a4 4 0 0 1 4 4V36a4 4 0 0 1-4 4H18.5Q17 40 16 38.87L4.32 25.51Q3 24 4.32 22.49L16 9.13Q17 8 18.5 8Z' +
  'M9 24a3 3 0 1 0 6 0a3 3 0 1 0-6 0Z';
/** Two steps in the highlight colour on a common base at y 34, 7 units wide, tops at 14 and 20. */
export const STEPS_48 = 'M19 14H26V20H33V34H19Z';
/** The last, lowest step: the price people get by buying together. */
export const LAST_48 = { x: 33, y: 26, width: 7, height: 8 };
/** All three steps as one outline, for an empty tag. */
export const STAIRS_48 = 'M19 14H26V20H33V26H40V34H19Z';

/** The simplified mark for 16–20 px: whole pixels, no hole. */
export const BODY_16 = 'M6 3H14a1 1 0 0 1 1 1V12a1 1 0 0 1-1 1H6L1 8Z';
export const STEPS_16 = 'M7 5H9V7H11V11H7Z';
export const LAST_16 = { x: 11, y: 9, width: 2, height: 2 };
