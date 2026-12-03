import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Checklist, DocumentType, EngagementDocument } from './models';

export type ReviewDecision = 'ACCEPT' | 'REJECT' | 'WAIVE';

@Injectable({ providedIn: 'root' })
export class DocumentApi {
  private readonly http = inject(HttpClient);

  checklist(engagementId: number): Observable<Checklist> {
    return this.http.get<Checklist>(`/api/v1/engagements/${engagementId}/documents`);
  }

  addItem(engagementId: number, documentType: DocumentType, description: string, required: boolean): Observable<EngagementDocument> {
    return this.http.post<EngagementDocument>(`/api/v1/engagements/${engagementId}/documents`, { documentType, description, required });
  }

  upload(documentId: number, file: File): Observable<EngagementDocument> {
    const form = new FormData();
    form.append('file', file, file.name);
    return this.http.post<EngagementDocument>(`/api/v1/documents/${documentId}/file`, form);
  }

  review(documentId: number, decision: ReviewDecision, reason: string | null): Observable<EngagementDocument> {
    return this.http.patch<EngagementDocument>(`/api/v1/documents/${documentId}/review`, { decision, reason });
  }

  /** Downloads through HttpClient so the bearer token is sent, then saves the blob. */
  download(document: EngagementDocument): void {
    this.http.get(`/api/v1/documents/${document.id}/file`, { responseType: 'blob' }).subscribe((blob) => {
      const url = URL.createObjectURL(blob);
      const a = Object.assign(window.document.createElement('a'), { href: url, download: document.fileName ?? 'document' });
      a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    });
  }
}
