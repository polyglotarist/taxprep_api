import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';

export interface DemoInfo {
  demo: boolean;
  /** ISO instant; only on the public demo. */
  nextResetAt: string | null;
  /** Largest upload the server accepts. */
  maxUploadMb: number;
  /** Invoices can be paid online with a pretend card. */
  testPayments: boolean;
}

/**
 * Whether this is the public demo (banner, reset time) and the upload limit. Asked once per page load;
 * a failure just means "not the demo" with the usual 10 MB limit.
 */
@Injectable({ providedIn: 'root' })
export class DemoInfoService {
  private readonly http = inject(HttpClient);
  readonly info = signal<DemoInfo | null>(null);
  readonly maxUploadMb = computed(() => this.info()?.maxUploadMb ?? 10);
  private loaded = false;

  load(): void {
    if (this.loaded) {
      return;
    }
    this.loaded = true;
    this.http.get<DemoInfo>('/api/v1/demo-info').subscribe({
      next: (info) => this.info.set(info),
      error: () => this.info.set({ demo: false, nextResetAt: null, maxUploadMb: 10, testPayments: false }),
    });
  }
}

/** "in 5 hours", "in 40 minutes", "soon": how long until the demo data is reset. */
export function resetsIn(nextResetAt: string, now = Date.now()): string {
  const minutes = Math.round((Date.parse(nextResetAt) - now) / 60_000);
  if (minutes < 5) {
    return 'soon';
  }
  if (minutes < 90) {
    return `in ${minutes} minutes`;
  }
  return `in ${Math.round(minutes / 60)} hours`;
}
