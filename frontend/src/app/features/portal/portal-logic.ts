import { EngagementStatus, PortalEngagement } from '../../core/models';

/** The five steps a client sees, instead of the firm's eleven statuses. */
export const STAGES = ['Agreement', 'Documents', 'Preparation', 'Filing', 'Done'] as const;

export function stageIndex(status: EngagementStatus): number {
  switch (status) {
    case 'DRAFT': case 'LETTER_SENT': return 0;
    case 'SIGNED': case 'AWAITING_DOCS': return 1;
    case 'IN_PREP': case 'IN_REVIEW': case 'READY_TO_FILE': case 'REJECTED': return 2;
    case 'FILED': return 3;
    default: return 4;
  }
}

export type Action = 'sign' | 'upload' | null;

/** What the client should do now, if anything. */
export function actionFor(e: PortalEngagement): Action {
  if (e.status === 'LETTER_SENT') return 'sign';
  if ((e.status === 'SIGNED' || e.status === 'AWAITING_DOCS') && e.documentsNeededFromYou > 0) return 'upload';
  return null;
}

/** One plain-language sentence for the client. */
export function headline(e: PortalEngagement): string {
  switch (e.status) {
    case 'DRAFT': return 'We are setting up your engagement.';
    case 'LETTER_SENT': return 'Please review and sign your engagement letter.';
    case 'SIGNED':
    case 'AWAITING_DOCS':
      if (e.documentsNeededFromYou > 0) {
        return e.documentsNeededFromYou === 1 ? 'We need 1 more document from you.' : `We need ${e.documentsNeededFromYou} more documents from you.`;
      }
      return e.documentsDone < e.documentsRequired
        ? 'Thank you! We are checking the documents you sent.'
        : 'Thank you, we have all your documents and will start soon.';
    case 'IN_PREP': return 'We are preparing your return.';
    case 'IN_REVIEW': return 'Your return is being checked by a reviewer.';
    case 'READY_TO_FILE': return 'Your return is ready to file.';
    case 'FILED': return 'Filed. We are waiting for the IRS to accept it.';
    case 'ACCEPTED': return 'Accepted by the IRS. You are all set.';
    case 'REJECTED': return 'The IRS sent it back. We are fixing it, no action needed from you.';
    default: return '';
  }
}
