import { Engagement, EngagementStatus } from '../../core/models';

/** Board columns, left to right. Finished work (accepted, canceled) is hidden unless asked for. */
export const ACTIVE_COLUMNS: EngagementStatus[] = [
  'DRAFT', 'LETTER_SENT', 'SIGNED', 'AWAITING_DOCS', 'IN_PREP', 'IN_REVIEW', 'READY_TO_FILE', 'FILED', 'REJECTED',
];
export const FINISHED_COLUMNS: EngagementStatus[] = ['ACCEPTED', 'CANCELED'];

export interface BoardFilter {
  taxYear: number | null;
  mineOnly: boolean;
  myEmail: string | null;
  showFinished: boolean;
}

export function columnsFor(filter: BoardFilter): EngagementStatus[] {
  return filter.showFinished ? [...ACTIVE_COLUMNS, ...FINISHED_COLUMNS] : ACTIVE_COLUMNS;
}

export function groupByStatus(engagements: Engagement[], filter: BoardFilter): Map<EngagementStatus, Engagement[]> {
  const columns = columnsFor(filter);
  const groups = new Map<EngagementStatus, Engagement[]>(columns.map((c) => [c, []]));
  for (const e of engagements) {
    if (filter.taxYear !== null && e.taxYear !== filter.taxYear) continue;
    if (filter.mineOnly && e.preparerEmail !== filter.myEmail) continue;
    groups.get(e.status)?.push(e);
  }
  for (const list of groups.values()) {
    list.sort(byDueDate);
  }
  return groups;
}

function byDueDate(a: Engagement, b: Engagement): number {
  if (a.dueDate === b.dueDate) return a.clientName.localeCompare(b.clientName);
  if (!a.dueDate) return 1;
  if (!b.dueDate) return -1;
  return a.dueDate.localeCompare(b.dueDate);
}

export type DueState = 'overdue' | 'soon' | 'ok' | 'none';

/** Overdue: past due and not filed. Soon: due within 30 days. Dates are compared as yyyy-mm-dd strings. */
export function dueState(e: Engagement, today: string): DueState {
  if (!e.dueDate || ['FILED', 'ACCEPTED', 'CANCELED'].includes(e.status)) return 'none';
  if (e.dueDate < today) return 'overdue';
  const in30 = new Date(today + 'T00:00:00Z');
  in30.setUTCDate(in30.getUTCDate() + 30);
  return e.dueDate <= in30.toISOString().slice(0, 10) ? 'soon' : 'ok';
}

export function taxYears(engagements: Engagement[]): number[] {
  return [...new Set(engagements.map((e) => e.taxYear))].sort((a, b) => b - a);
}
