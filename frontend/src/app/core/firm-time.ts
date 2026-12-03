/**
 * The office's time zone. Appointment rules on the server use the same zone (app.firm.time-zone),
 * so times are always shown in it, whatever the viewer's computer is set to.
 */
export const FIRM_TIME_ZONE = 'America/New_York';
export const FIRM_ZONE_LABEL = 'ET';

const dayFormat = new Intl.DateTimeFormat('en-US', { timeZone: FIRM_TIME_ZONE, weekday: 'long', month: 'long', day: 'numeric' });
const timeFormat = new Intl.DateTimeFormat('en-US', { timeZone: FIRM_TIME_ZONE, hour: 'numeric', minute: '2-digit' });
const keyFormat = new Intl.DateTimeFormat('en-CA', { timeZone: FIRM_TIME_ZONE, year: 'numeric', month: '2-digit', day: '2-digit' });

/** "Friday, December 4" */
export function firmDay(iso: string): string {
  return dayFormat.format(new Date(iso));
}

/** "10:00 AM" */
export function firmTime(iso: string): string {
  return timeFormat.format(new Date(iso));
}

/** "2026-12-04": the office's calendar day, for grouping. */
export function firmDate(iso: string | Date): string {
  return keyFormat.format(typeof iso === 'string' ? new Date(iso) : iso);
}

/** The next weekday (Mon-Fri) after today in the office's time zone, as yyyy-mm-dd. */
export function nextBusinessDay(from: Date = new Date()): string {
  const d = new Date(`${firmDate(from)}T12:00:00Z`);
  do {
    d.setUTCDate(d.getUTCDate() + 1);
  } while (d.getUTCDay() === 0 || d.getUTCDay() === 6);
  return d.toISOString().slice(0, 10);
}
