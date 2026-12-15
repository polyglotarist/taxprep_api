import { describe, expect, it } from 'vitest';
import { estimateYears, needsAnswer } from './estimate-api';
import { Estimate } from './models';

describe('estimates', () => {
  it('waits for the firm when new or when the price expired', () => {
    expect(needsAnswer({ status: 'NEW', expired: false } as Estimate)).toBe(true);
    expect(needsAnswer({ status: 'QUOTED', expired: false } as Estimate)).toBe(false);
    expect(needsAnswer({ status: 'QUOTED', expired: true } as Estimate)).toBe(true);
  });

  it('offers this year and the three before', () => {
    expect(estimateYears(new Date(2026, 11, 15))).toEqual([2026, 2025, 2024, 2023]);
  });
});
