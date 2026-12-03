import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Appointment } from './models';

export interface NewAppointment {
  clientId: number;
  preparerId: number;
  engagementId: number | null;
  startsAt: string;
  minutes: number;
  topic: string;
}

@Injectable({ providedIn: 'root' })
export class AppointmentApi {
  private readonly http = inject(HttpClient);

  search(filter: { from?: string; to?: string; preparerId?: number; clientId?: number } = {}): Observable<Appointment[]> {
    let params = new HttpParams();
    for (const [k, v] of Object.entries(filter)) {
      if (v !== undefined && v !== null) params = params.set(k, v);
    }
    return this.http.get<Appointment[]>('/api/v1/appointments', { params });
  }

  slots(preparerId: number, date: string, minutes: number): Observable<string[]> {
    return this.http.get<string[]>('/api/v1/appointments/slots', { params: { preparerId, date, minutes } });
  }

  book(body: NewAppointment): Observable<Appointment> {
    return this.http.post<Appointment>('/api/v1/appointments', body);
  }

  cancel(id: number): Observable<Appointment> {
    return this.http.post<Appointment>(`/api/v1/appointments/${id}/cancel`, {});
  }
}
