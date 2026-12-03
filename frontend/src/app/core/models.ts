/** Shapes returned by the TaxPrep API (see Swagger at /swagger-ui.html). */

export type Role = 'ADMIN' | 'PREPARER' | 'REVIEWER' | 'FRONT_DESK' | 'CLIENT';

export interface Page<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

export type EngagementStatus =
  | 'DRAFT' | 'LETTER_SENT' | 'SIGNED' | 'AWAITING_DOCS' | 'IN_PREP' | 'IN_REVIEW'
  | 'READY_TO_FILE' | 'FILED' | 'ACCEPTED' | 'REJECTED' | 'CANCELED';

export interface Engagement {
  id: number;
  clientId: number;
  clientName: string;
  serviceId: number;
  serviceCode: string;
  serviceName: string;
  taxYear: number;
  preparerId: number | null;
  preparerEmail: string | null;
  status: EngagementStatus;
  allowedNextStatuses: EngagementStatus[];
  extensionFiled: boolean;
  dueDate: string | null;
  quotedFee: number;
  notes: string | null;
  signedAt: string | null;
  filedAt: string | null;
  createdAt: string;
}

export type ClientType = 'INDIVIDUAL' | 'BUSINESS';

export interface Client {
  id: number;
  clientType: ClientType;
  displayName: string;
  firstName: string;
  lastName: string;
  businessName: string | null;
  email: string;
  phone: string | null;
  street: string | null;
  city: string | null;
  state: string | null;
  zip: string | null;
  filingStatus: string | null;
  maskedTaxId: string | null;
  notes: string | null;
  anonymised: boolean;
}

/** Human labels for statuses, in workflow order. */
export const STATUS_LABELS: Record<EngagementStatus, string> = {
  DRAFT: 'Draft',
  LETTER_SENT: 'Letter sent',
  SIGNED: 'Signed',
  AWAITING_DOCS: 'Awaiting documents',
  IN_PREP: 'In preparation',
  IN_REVIEW: 'In review',
  READY_TO_FILE: 'Ready to file',
  FILED: 'Filed',
  ACCEPTED: 'Accepted',
  REJECTED: 'Rejected',
  CANCELED: 'Canceled',
};
