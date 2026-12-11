import { resetsIn } from './demo-info';

describe('resetsIn', () => {
  const now = Date.parse('2026-12-11T12:00:00Z');

  it('says soon when the reset is minutes away or overdue', () => {
    expect(resetsIn('2026-12-11T12:03:00Z', now)).toBe('soon');
    expect(resetsIn('2026-12-11T11:00:00Z', now)).toBe('soon');
  });

  it('counts minutes under an hour and a half, hours after that', () => {
    expect(resetsIn('2026-12-11T12:40:00Z', now)).toBe('in 40 minutes');
    expect(resetsIn('2026-12-11T17:10:00Z', now)).toBe('in 5 hours');
  });
});
