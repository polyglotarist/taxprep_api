import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Client, ClientRequest, ClientType, Page } from './models';

const BASE = '/api/v1/clients';

@Injectable({ providedIn: 'root' })
export class ClientApi {
  private readonly http = inject(HttpClient);

  search(query: string, type: ClientType | null, page: number, size: number): Observable<Page<Client>> {
    let params = new HttpParams().set('page', page).set('size', size).set('sort', 'lastName,asc');
    if (query.trim()) {
      params = params.set('query', query.trim());
    }
    if (type) {
      params = params.set('type', type);
    }
    return this.http.get<Page<Client>>(BASE, { params });
  }

  get(id: number): Observable<Client> {
    return this.http.get<Client>(`${BASE}/${id}`);
  }

  create(body: ClientRequest): Observable<Client> {
    return this.http.post<Client>(BASE, body);
  }

  update(id: number, body: ClientRequest): Observable<Client> {
    return this.http.put<Client>(`${BASE}/${id}`, body);
  }

  grantPortalAccess(id: number, email: string, password: string): Observable<Client> {
    return this.http.post<Client>(`${BASE}/${id}/portal-access`, { email, password });
  }

  revokePortalAccess(id: number): Observable<Client> {
    return this.http.delete<Client>(`${BASE}/${id}/portal-access`);
  }
}
