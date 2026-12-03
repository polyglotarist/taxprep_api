import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map, shareReplay } from 'rxjs';
import { Page, Staff, TaxService } from './models';

/** Lists that rarely change during a session: active services and staff. Cached per page load. */
@Injectable({ providedIn: 'root' })
export class CatalogApi {
  private readonly http = inject(HttpClient);

  readonly activeServices$: Observable<TaxService[]> = this.http
    .get<Page<TaxService>>('/api/v1/services', { params: new HttpParams().set('active', true).set('size', 100).set('sort', 'code') })
    .pipe(map((p) => p.content), shareReplay(1));

  /** Enabled preparers with their current workload; not cached, because workload changes as people assign. */
  preparers(): Observable<Staff[]> {
    return this.http.get<Staff[]>('/api/v1/staff', { params: { role: 'PREPARER' } })
      .pipe(map((list) => list.filter((s) => s.enabled)));
  }
}
