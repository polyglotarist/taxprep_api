import { describe, expect, it } from 'vitest';
import { Staff, staffLabel } from './models';

const sam: Staff = { id: 2, email: 'preparer@taxprep.test', fullName: 'Sam Rivera', role: 'PREPARER', enabled: true,
  capacity: 25, openEngagements: 4, overdueEngagements: 1 };

describe('staffLabel', () => {
  it('shows name and workload against capacity', () => {
    expect(staffLabel(sam)).toBe('Sam Rivera · 4/25 open');
  });

  it('falls back to the email and drops the limit when there is none', () => {
    expect(staffLabel({ ...sam, fullName: null, capacity: null })).toBe('preparer@taxprep.test · 4 open');
  });
});
