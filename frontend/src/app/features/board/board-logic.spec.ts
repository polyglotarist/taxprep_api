import { describe, expect, it } from 'vitest';
import { Engagement, EngagementStatus } from '../../core/models';
import { ACTIVE_COLUMNS, BoardFilter, columnsFor, dueState, groupByStatus, taxYears } from './board-logic';

function engagement(id: number, status: EngagementStatus, extra: Partial<Engagement> = {}): Engagement {
  return {
    id, clientId: id, clientName: `Client ${id}`, serviceId: 1, serviceCode: '1040', serviceName: 'Form 1040',
    taxYear: 2026, preparerId: 2, preparerEmail: 'preparer@taxprep.test', preparerName: 'Sam Rivera', status, allowedNextStatuses: [],
    extensionFiled: false, dueDate: '2027-04-15', quotedFee: 275, notes: null, signedAt: null, filedAt: null,
    createdAt: '2026-12-01T00:00:00Z', originalDueDate: '2027-04-15', extendsEngagementId: null,
    extendsLabel: null, extensionEngagementId: null, extensionLabel: null, resultAmount: null, needsReturnSignature: true, returnSignedAt: null, returnSignedBy: null, ...extra,
  };
}

const ALL: BoardFilter = { taxYear: null, mineOnly: false, myEmail: 'preparer@taxprep.test', showFinished: false };

describe('board logic', () => {
  it('hides finished columns unless asked', () => {
    expect(columnsFor(ALL)).toEqual(ACTIVE_COLUMNS);
    expect(columnsFor({ ...ALL, showFinished: true })).toContain('ACCEPTED');
  });

  it('groups by status and sorts by due date, undated last', () => {
    const groups = groupByStatus([
      engagement(1, 'IN_PREP', { dueDate: '2027-04-15' }),
      engagement(2, 'IN_PREP', { dueDate: null }),
      engagement(3, 'IN_PREP', { dueDate: '2027-03-15' }),
      engagement(4, 'ACCEPTED'),
    ], ALL);

    expect(groups.get('IN_PREP')!.map((e) => e.id)).toEqual([3, 1, 2]);
    expect(groups.has('ACCEPTED')).toBe(false);
  });

  it('filters by tax year and by preparer', () => {
    const list = [
      engagement(1, 'DRAFT', { taxYear: 2025 }),
      engagement(2, 'DRAFT', { preparerEmail: 'preparer2@taxprep.test' }),
      engagement(3, 'DRAFT'),
    ];

    expect(groupByStatus(list, { ...ALL, taxYear: 2025 }).get('DRAFT')!.map((e) => e.id)).toEqual([1]);
    expect(groupByStatus(list, { ...ALL, mineOnly: true }).get('DRAFT')!.map((e) => e.id)).toEqual([1, 3]);
  });

  it('marks overdue and due-soon work, but not filed work', () => {
    const today = '2027-04-01';
    expect(dueState(engagement(1, 'IN_PREP', { dueDate: '2027-03-15' }), today)).toBe('overdue');
    expect(dueState(engagement(2, 'IN_PREP', { dueDate: '2027-04-15' }), today)).toBe('soon');
    expect(dueState(engagement(3, 'IN_PREP', { dueDate: '2027-10-15' }), today)).toBe('ok');
    expect(dueState(engagement(4, 'FILED', { dueDate: '2027-03-15' }), today)).toBe('none');
    expect(dueState(engagement(5, 'IN_PREP', { dueDate: null }), today)).toBe('none');
  });

  it('lists tax years newest first without duplicates', () => {
    expect(taxYears([engagement(1, 'DRAFT', { taxYear: 2025 }), engagement(2, 'DRAFT'), engagement(3, 'DRAFT')]))
      .toEqual([2026, 2025]);
  });
});
