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
  preparerName: string | null;
  status: EngagementStatus;
  allowedNextStatuses: EngagementStatus[];
  extensionFiled: boolean;
  dueDate: string | null;
  quotedFee: number;
  notes: string | null;
  signedAt: string | null;
  filedAt: string | null;
  createdAt: string;
  /** Deadline without any extension. */
  originalDueDate: string | null;
  /** For a Form 4868 / 7004 engagement: the return it extends. */
  extendsEngagementId: number | null;
  extendsLabel: string | null;
  /** For a return: its extension engagement, if any (only on the single-engagement response). */
  extensionEngagementId: number | null;
  extensionLabel: string | null;
  /** What the return says: positive = refund, negative = tax owed; null until entered. */
  resultAmount: number | null;
  needsReturnSignature: boolean;
  returnSignedAt: string | null;
  returnSignedBy: string | null;
}

export type EstimateStatus = 'NEW' | 'QUOTED' | 'ACCEPTED' | 'DECLINED' | 'CLOSED';

/** A client's request for a price, as the front desk sees it. */
export interface Estimate {
  id: number;
  clientId: number;
  clientName: string;
  clientEmail: string;
  clientPhone: string | null;
  serviceId: number;
  serviceCode: string;
  serviceName: string;
  baseFee: number;
  taxYear: number;
  details: string | null;
  status: EstimateStatus;
  quotedFee: number | null;
  reply: string | null;
  preparerId: number | null;
  preparerName: string | null;
  validUntil: string | null;
  expired: boolean;
  requestedAt: string;
  engagementId: number | null;
}

export interface PortalEstimate {
  id: number;
  serviceCode: string;
  serviceName: string;
  startingFee: number;
  taxYear: number;
  details: string | null;
  status: EstimateStatus;
  quotedFee: number | null;
  reply: string | null;
  preparerName: string | null;
  validUntil: string | null;
  expired: boolean;
  requestedAt: string;
  engagementId: number | null;
}

/** Pretend cards for test payments; the server knows no others. */
export type TestCard = 'VISA_4242' | 'VISA_0002';

/** Extension services and the returns each can extend (mirrors the server rule). */
export const EXTENSION_FOR: Record<string, string[]> = {
  '4868': ['1040', '1040-SC'],
  '7004': ['1120', '1120-S', '1065'],
};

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
  portalEmail: string | null;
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

export interface StatusChange {
  fromStatus: EngagementStatus | null;
  toStatus: EngagementStatus;
  changedBy: string;
  note: string | null;
  changedAt: string;
}

export interface TaxService {
  id: number;
  code: string;
  name: string;
  baseFee: number;
  estimatedHours: number;
  description: string | null;
  active: boolean;
  categoryCode: string;
  categoryName: string;
}

export interface Staff {
  id: number;
  email: string;
  fullName: string | null;
  role: Role;
  enabled: boolean;
  capacity: number | null;
  openEngagements: number;
  overdueEngagements: number;
}

export const ROLE_LABELS: Record<Role, string> = {
  ADMIN: 'Admin', PREPARER: 'Preparer', REVIEWER: 'Reviewer', FRONT_DESK: 'Front desk', CLIENT: 'Client',
};

/** "Sam Rivera · 4/25 open" for dropdowns. */
export function staffLabel(s: Staff): string {
  const name = s.fullName ?? s.email;
  return s.capacity ? `${name} · ${s.openEngagements}/${s.capacity} open` : `${name} · ${s.openEngagements} open`;
}

export type DocumentStatus = 'REQUESTED' | 'RECEIVED' | 'ACCEPTED' | 'REJECTED' | 'WAIVED';
export type DocumentType =
  | 'PHOTO_ID' | 'PRIOR_YEAR_RETURN' | 'W2' | 'FORM_1099_INT' | 'FORM_1099_NEC' | 'FORM_1098' | 'PROFIT_LOSS'
  | 'BALANCE_SHEET' | 'BANK_STATEMENT' | 'IRS_NOTICE' | 'OTHER';

export const DOCUMENT_TYPE_LABELS: Record<DocumentType, string> = {
  PHOTO_ID: 'Photo ID',
  PRIOR_YEAR_RETURN: 'Prior-year return',
  W2: 'W-2',
  FORM_1099_INT: '1099-INT / DIV',
  FORM_1099_NEC: '1099-NEC / K',
  FORM_1098: '1098',
  PROFIT_LOSS: 'Profit & loss',
  BALANCE_SHEET: 'Balance sheet',
  BANK_STATEMENT: 'Bank statements',
  IRS_NOTICE: 'IRS notice',
  OTHER: 'Other',
};

export interface EngagementDocument {
  id: number;
  engagementId: number;
  documentType: DocumentType;
  description: string;
  required: boolean;
  status: DocumentStatus;
  rejectionReason: string | null;
  fileName: string | null;
  contentType: string | null;
  sizeBytes: number | null;
  uploadedBy: string | null;
  uploadedAt: string | null;
  reviewedBy: string | null;
  reviewedAt: string | null;
}

export interface Checklist {
  engagementId: number;
  items: EngagementDocument[];
  requiredCount: number;
  requiredDone: number;
  percentComplete: number;
  complete: boolean;
}

export type InvoiceStatus = 'DRAFT' | 'ISSUED' | 'PAID' | 'VOID';
export type LineType = 'SERVICE_FEE' | 'EXTRA' | 'DISCOUNT';
export type PaymentMethod = 'CARD' | 'CASH' | 'CHECK' | 'ACH';

export interface Invoice {
  id: number;
  invoiceNumber: string;
  engagementId: number;
  clientId: number;
  clientName: string;
  serviceCode: string;
  taxYear: number;
  status: InvoiceStatus;
  issuedOn: string | null;
  dueOn: string | null;
  overdue: boolean;
  lines: { id: number; lineType: LineType; description: string; quantity: number; unitPrice: number; amount: number }[];
  payments: { id: number; amount: number; method: PaymentMethod; reference: string | null; receivedOn: string; recordedBy: string }[];
  subtotal: number;
  discountTotal: number;
  total: number;
  amountPaid: number;
  balance: number;
  notes: string | null;
}

export type ClientRequest = Omit<Client, 'id' | 'displayName' | 'maskedTaxId' | 'anonymised' | 'portalEmail'> & { taxIdLast4: string | null };

/** Client portal shapes: no internal notes or staff details. */
export interface PortalProfile {
  displayName: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  street: string | null;
  city: string | null;
  state: string | null;
  zip: string | null;
  maskedTaxId: string | null;
}

export interface PortalEngagement {
  id: number;
  serviceCode: string;
  serviceName: string;
  taxYear: number;
  status: EngagementStatus;
  dueDate: string | null;
  extensionFiled: boolean;
  quotedFee: number;
  documentsRequired: number;
  documentsDone: number;
  documentsNeededFromYou: number;
  unreadMessages: number;
  /** The finished return, once reviewed: positive = refund, negative = tax owed. */
  resultAmount: number | null;
  returnNeedsSignature: boolean;
  returnSignedAt: string | null;
}

export interface PortalDocument {
  id: number;
  documentType: DocumentType;
  description: string;
  required: boolean;
  status: DocumentStatus;
  rejectionReason: string | null;
  fileName: string | null;
  sizeBytes: number | null;
  uploadedAt: string | null;
}

export interface PortalInvoice {
  id: number;
  engagementId: number;
  invoiceNumber: string;
  serviceCode: string;
  taxYear: number;
  status: InvoiceStatus;
  issuedOn: string | null;
  dueOn: string | null;
  overdue: boolean;
  lines: { description: string; quantity: number; amount: number }[];
  total: number;
  amountPaid: number;
  balance: number;
  paidOn: string | null;
  paidWith: string | null;
}

export interface ReviewRound {
  id: number;
  engagementId: number;
  round: number;
  submittedBy: string;
  submittedAt: string;
  decision: 'APPROVED' | 'RETURNED' | null;
  reviewedBy: string | null;
  comments: string | null;
  decidedAt: string | null;
}

export interface ReviewQueueItem {
  engagementId: number;
  clientName: string;
  serviceCode: string;
  taxYear: number;
  dueDate: string | null;
  preparerName: string | null;
  round: number;
  submittedBy: string;
  submittedAt: string;
}

export interface Message {
  id: number;
  engagementId: number;
  fromClient: boolean;
  senderName: string;
  /** Not sent to clients for staff messages. */
  senderEmail: string | null;
  body: string;
  sentAt: string;
  readAt: string | null;
}

export interface InboxItem {
  engagementId: number;
  clientName: string;
  serviceCode: string;
  taxYear: number;
  preparerName: string | null;
  unread: number;
  lastMessageAt: string;
}

export type AppointmentStatus = 'BOOKED' | 'CANCELED';

export interface Appointment {
  id: number;
  clientId: number;
  clientName: string;
  preparerId: number;
  preparerName: string;
  engagementId: number | null;
  engagementLabel: string | null;
  startsAt: string;
  endsAt: string;
  topic: string;
  status: AppointmentStatus;
  bookedBy: string;
}

export interface PortalAppointment {
  id: number;
  preparerName: string;
  engagementLabel: string | null;
  startsAt: string;
  endsAt: string;
  topic: string;
  status: AppointmentStatus;
}
