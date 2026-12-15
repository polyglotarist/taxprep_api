import { EngagementStatus, PortalEngagement, PortalInvoice } from '../../core/models';

/** The steps a client sees after accepting a price, instead of the firm's eleven statuses. */
export const STAGES = ['Agreement', 'Documents', 'Preparation', 'Your approval', 'Filing', 'Payment'] as const;

/** Planning, audit support and bookkeeping have no return to approve or file. */
const ADVISORY_STAGES = ['Agreement', 'Documents', 'Our work', 'Payment'] as const;

export function isAdvisory(serviceCode: string): boolean {
  return ['PLAN', 'AUDIT', 'BOOK'].includes(serviceCode);
}

export function stagesFor(e: PortalEngagement): readonly string[] {
  return isAdvisory(e.serviceCode) ? ADVISORY_STAGES : STAGES;
}

/** Index into stagesFor(e); its length means everything is done. */
export function stageIndex(e: PortalEngagement, invoice?: PortalInvoice): number {
  const owes = invoice?.status === 'ISSUED';
  if (isAdvisory(e.serviceCode) && (e.status === 'READY_TO_FILE' || e.status === 'FILED' || e.status === 'ACCEPTED')) {
    return owes ? 3 : e.status === 'READY_TO_FILE' ? 2 : ADVISORY_STAGES.length;
  }
  switch (e.status) {
    case 'DRAFT': case 'LETTER_SENT': return 0;
    case 'SIGNED': case 'AWAITING_DOCS': return 1;
    case 'IN_PREP': case 'IN_REVIEW': case 'REJECTED': return 2;
    case 'READY_TO_FILE': return e.returnNeedsSignature ? 3 : 4;
    case 'FILED': return 4;
    default: return owes ? 5 : STAGES.length;
  }
}

export type Action = 'sign' | 'upload' | 'approve' | 'pay' | null;

/** What the client should do now, if anything. */
export function actionFor(e: PortalEngagement, invoice?: PortalInvoice): Action {
  if (e.status === 'LETTER_SENT') return 'sign';
  if ((e.status === 'SIGNED' || e.status === 'AWAITING_DOCS') && e.documentsNeededFromYou > 0) return 'upload';
  if (e.returnNeedsSignature) return 'approve';
  if ((e.status === 'FILED' || e.status === 'ACCEPTED') && invoice?.status === 'ISSUED') return 'pay';
  return null;
}

/** One plain-language sentence for the client. */
export function headline(e: PortalEngagement, invoice?: PortalInvoice): string {
  const owes = invoice?.status === 'ISSUED';
  if (isAdvisory(e.serviceCode)) {
    switch (e.status) {
      case 'IN_PREP': case 'IN_REVIEW': case 'READY_TO_FILE': case 'REJECTED': return 'We are working on it and will write to you here.';
      case 'FILED': case 'ACCEPTED': return owes ? 'Our work is done. Your invoice is ready to pay.' : 'All done. Thank you for choosing us!';
    }
  }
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
    case 'READY_TO_FILE': return e.returnNeedsSignature
      ? 'Your return is finished. Check the result and sign, and we will file it.'
      : 'Thank you. We are filing your return now.';
    case 'FILED': return owes
      ? 'Your return is filed. Your invoice is ready to pay.'
      : 'Your return is filed. We are waiting for the IRS to accept it.';
    case 'ACCEPTED': return owes
      ? 'Accepted by the IRS. All that is left is your invoice.'
      : 'All done: your return was accepted by the IRS. Thank you for choosing us!';
    case 'REJECTED': return 'The IRS sent it back. We are fixing it, no action needed from you.';
    default: return '';
  }
}

/** Returns waiting for the client come first; the rest keep their order. */
export function waitingForClientFirst(list: PortalEngagement[], action: (e: PortalEngagement) => Action): PortalEngagement[] {
  return [...list.filter((e) => action(e)), ...list.filter((e) => !action(e))];
}

/** Puts the ticked situations and the free text into one note for the front desk. */
export function estimateDetails(situation: string[], text: string): string | null {
  return [situation.join(', '), text.trim()].filter(Boolean).join('\n\n') || null;
}

/** "You get a refund of" / "You owe the IRS": how to introduce the result of a return. */
export function resultLabel(amount: number): string {
  return amount > 0 ? 'Your refund' : amount < 0 ? 'You owe the IRS' : 'No refund and nothing owed';
}

/** Public demo only: which staff login moves this return forward, so one person can play the whole story. */
export function demoTip(e: PortalEngagement, invoice?: PortalInvoice): string | null {
  if (actionFor(e, invoice)) return null;
  switch (e.status) {
    case 'DRAFT': return 'Sign in as Preparer, open this return and move it to "Letter sent".';
    case 'SIGNED':
    case 'AWAITING_DOCS': return 'Sign in as Preparer, open this return, accept the documents and move it on to "In preparation".';
    case 'REJECTED': return 'Sign in as Preparer and move this return back to "In preparation".';
    case 'IN_PREP': return 'Sign in as Preparer, enter the refund or tax owed and move this return to "In review".';
    case 'IN_REVIEW': return 'Sign in as Reviewer, open the Review queue and approve this return.';
    case 'READY_TO_FILE': return 'Sign in as Preparer and move this return to "Filed". The invoice goes out by itself.';
    case 'FILED': return isAdvisory(e.serviceCode) ? null : 'Sign in as Preparer and move this return to "Accepted".';
    default: return null;
  }
}
