import { describe, expect, it } from 'vitest';

import { axisTicks, currentStep, filledShare, MIN_STEP_HEIGHT, priceSteps, stepHeight, xPercent } from './priceSteps';

const tiers = [
  { minParticipants: 12, unitPrice: 79 },
  { minParticipants: 6, unitPrice: 88 },
];

describe('priceSteps', () => {
  it('starts with the base price and closes the last tier at the place limit', () => {
    expect(priceSteps(98, tiers, 24)).toEqual([
      { from: 0, to: 6, price: 98 },
      { from: 6, to: 12, price: 88 },
      { from: 12, to: 24, price: 79 },
    ]);
  });

  it('has no base step when the first tier starts at one person', () => {
    expect(priceSteps(50, [{ minParticipants: 1, unitPrice: 45 }], 10)).toEqual([{ from: 1, to: 10, price: 45 }]);
  });

  it('leaves out a tier the place limit never lets anyone reach', () => {
    const steps = priceSteps(98, [...tiers, { minParticipants: 24, unitPrice: 70 }], 24);
    expect(steps.map((s) => s.price)).toEqual([98, 88, 79]);
  });

  it('is one step of the base price without tiers', () => {
    expect(priceSteps(42, [], 30)).toEqual([{ from: 0, to: 30, price: 42 }]);
  });
});

describe('chart geometry', () => {
  const steps = priceSteps(98, tiers, 24);

  it('places participants on the axis within the limit', () => {
    expect(xPercent(12, 24)).toBe(50);
    expect(xPercent(-3, 24)).toBe(0);
    expect(xPercent(30, 24)).toBe(100);
    expect(xPercent(5, 0)).toBe(0);
  });

  it('gives the dearest step the full height and the cheapest the minimum', () => {
    expect(stepHeight(98, steps)).toBe(100);
    expect(stepHeight(79, steps)).toBe(MIN_STEP_HEIGHT);
    expect(stepHeight(88, steps)).toBeGreaterThan(MIN_STEP_HEIGHT);
    expect(stepHeight(88, steps)).toBeLessThan(100);
  });

  it('draws every step at full height when all prices are equal', () => {
    expect(stepHeight(40, [{ from: 0, to: 10, price: 40 }])).toBe(100);
  });

  it('finds the step whose price applies now', () => {
    expect(currentStep(steps, 0)).toBe(0);
    expect(currentStep(steps, 5)).toBe(0);
    expect(currentStep(steps, 6)).toBe(1);
    expect(currentStep(steps, 24)).toBe(2);
  });

  it('fills a step with the participants who reached it', () => {
    expect(filledShare(steps[0]!, 0)).toBe(0);
    expect(filledShare(steps[0]!, 3)).toBe(0.5);
    expect(filledShare(steps[0]!, 9)).toBe(1);
    expect(filledShare(steps[2]!, 24)).toBe(1);
  });

  it('does not divide by zero for an empty step', () => {
    expect(filledShare({ from: 5, to: 5, price: 10 }, 4)).toBe(0);
    expect(filledShare({ from: 5, to: 5, price: 10 }, 5)).toBe(1);
  });

  it('marks where each step starts and the limit', () => {
    expect(axisTicks(steps, 24)).toEqual([0, 6, 12, 24]);
  });
});
