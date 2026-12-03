import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Client, ClientType, Page } from './models';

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
    return this.http.get<Page<Client>>('/api/v1/clients', { params });
  }
}
