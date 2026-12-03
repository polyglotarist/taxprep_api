import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Role, Staff } from './models';

export interface NewStaff {
  email: string;
  fullName: string;
  role: Role;
  password: string;
  capacity: number | null;
}

export interface StaffChange {
  fullName?: string;
  role?: Role;
  /** 0 clears the limit. */
  capacity?: number;
  enabled?: boolean;
}

@Injectable({ providedIn: 'root' })
export class StaffApi {
  private readonly http = inject(HttpClient);

  list(): Observable<Staff[]> {
    return this.http.get<Staff[]>('/api/v1/staff');
  }

  create(body: NewStaff): Observable<Staff> {
    return this.http.post<Staff>('/api/v1/staff', body);
  }

  update(id: number, change: StaffChange): Observable<Staff> {
    return this.http.patch<Staff>(`/api/v1/staff/${id}`, change);
  }

  reassignAll(fromId: number, toPreparerId: number): Observable<{ moved: number }> {
    return this.http.post<{ moved: number }>(`/api/v1/staff/${fromId}/reassign`, { toPreparerId });
  }
}
