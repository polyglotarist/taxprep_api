import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Invoice, InvoiceStatus, LineType, Page, PaymentMethod } from './models';

const BASE = '/api/v1/invoices';

@Injectable({ providedIn: 'root' })
export class InvoiceApi {
  private readonly http = inject(HttpClient);

  list(filter: { status?: InvoiceStatus; clientId?: number; engagementId?: number } = {}): Observable<Page<Invoice>> {
    let params = new HttpParams().set('size', 200).set('sort', 'id,desc');
    for (const [key, value] of Object.entries(filter)) {
      if (value !== undefined && value !== null) params = params.set(key, value);
    }
    return this.http.get<Page<Invoice>>(BASE, { params });
  }

  create(engagementId: number): Observable<Invoice> {
    return this.http.post<Invoice>(BASE, { engagementId });
  }

  addLine(id: number, lineType: LineType, description: string, quantity: number, unitPrice: number): Observable<Invoice> {
    return this.http.post<Invoice>(`${BASE}/${id}/lines`, { lineType, description, quantity, unitPrice });
  }

  removeLine(id: number, lineId: number): Observable<Invoice> {
    return this.http.delete<Invoice>(`${BASE}/${id}/lines/${lineId}`);
  }

  issue(id: number): Observable<Invoice> {
    return this.http.post<Invoice>(`${BASE}/${id}/issue`, {});
  }

  recordPayment(id: number, amount: number, method: PaymentMethod, reference: string | null): Observable<Invoice> {
    return this.http.post<Invoice>(`${BASE}/${id}/payments`, { amount, method, reference });
  }

  void(id: number): Observable<Invoice> {
    return this.http.post<Invoice>(`${BASE}/${id}/void`, {});
  }
}
