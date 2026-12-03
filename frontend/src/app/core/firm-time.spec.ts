import { describe, expect, it } from 'vitest';
import { firmDate, firmDay, firmTime, nextBusinessDay } from './firm-time';

describe('firm time', () => {
  it('shows times in the office time zone whatever the viewer uses', () => {
    expect(firmTime('2026-12-04T15:00:00Z')).toBe('10:00 AM');
    expect(firmDay('2026-12-04T15:00:00Z')).toBe('Friday, December 4');
    expect(firmDate('2026-12-05T03:00:00Z')).toBe('2026-12-04');   // still Friday evening in New York
  });

  it('finds the next weekday', () => {
    expect(nextBusinessDay(new Date('2026-12-03T15:00:00Z'))).toBe('2026-12-04');   // Thu -> Fri
    expect(nextBusinessDay(new Date('2026-12-04T15:00:00Z'))).toBe('2026-12-07');   // Fri -> Mon
    expect(nextBusinessDay(new Date('2026-12-06T15:00:00Z'))).toBe('2026-12-07');   // Sun -> Mon
  });
});
