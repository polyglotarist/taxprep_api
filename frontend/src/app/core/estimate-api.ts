import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, shareReplay } from 'rxjs';
import { AuthService } from './auth.service';
import { Estimate, PortalEstimate, TaxService } from './models';

/** Asking for a price (public site and portal) and answering it (front desk). */
@Injectable({ providedIn: 'root' })
export class EstimateApi {
  private readonly http = inject(HttpClient);

  /** Services and starting prices; works without signing in. */
  readonly services$: Observable<TaxService[]> = this.http.get<TaxService[]>('/api/v1/public/services').pipe(shareReplay(1));

  mine(): Observable<PortalEstimate[]> {
    return this.http.get<PortalEstimate[]>('/api/v1/portal/estimates');
  }

  request(serviceId: number, taxYear: number, details: string | null): Observable<PortalEstimate> {
    return this.http.post<PortalEstimate>('/api/v1/portal/estimates', { serviceId, taxYear, details });
  }

  accept(id: number): Observable<PortalEstimate> {
    return this.http.post<PortalEstimate>(`/api/v1/portal/estimates/${id}/accept`, {});
  }

  decline(id: number): Observable<PortalEstimate> {
    return this.http.post<PortalEstimate>(`/api/v1/portal/estimates/${id}/decline`, {});
  }

  open(): Observable<Estimate[]> {
    return this.http.get<Estimate[]>('/api/v1/estimates');
  }

  quote(id: number, fee: number, preparerId: number | null, message: string | null): Observable<Estimate> {
    return this.http.post<Estimate>(`/api/v1/estimates/${id}/quote`, { fee, preparerId, message });
  }

  close(id: number, reason: string): Observable<Estimate> {
    return this.http.post<Estimate>(`/api/v1/estimates/${id}/close`, { reason });
  }
}

/** Requests the firm still has to answer, for the badge in the side menu. */
@Injectable({ providedIn: 'root' })
export class WaitingRequests {
  private readonly api = inject(EstimateApi);
  private readonly auth = inject(AuthService);
  private readonly list = signal<Estimate[]>([]);
  readonly count = computed(() => this.list().filter(needsAnswer).length);

  refresh(): void {
    if (!this.auth.hasAnyRole('ADMIN', 'FRONT_DESK')) {
      this.list.set([]);
      return;
    }
    this.api.open().subscribe({ next: (list) => this.list.set(list), error: () => undefined });
  }
}

/** New, or the price ran out before the client answered. */
export function needsAnswer(e: Estimate): boolean {
  return e.status === 'NEW' || e.expired;
}

/** The current year and the three before it, as the years a client usually asks about. */
export function estimateYears(now = new Date()): number[] {
  return [0, 1, 2, 3].map((back) => now.getFullYear() - back);
}
