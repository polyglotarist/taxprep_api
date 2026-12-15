import { describe, expect, it } from 'vitest';
import { EngagementStatus, InvoiceStatus, PortalEngagement, PortalInvoice } from '../../core/models';
import { actionFor, demoTip, estimateDetails, headline, resultLabel, STAGES, stageIndex, stagesFor, waitingForClientFirst } from './portal-logic';

function e(status: EngagementStatus, done = 0, required = 3, neededFromYou = required - done): PortalEngagement {
  return { id: 1, serviceCode: '1040', serviceName: 'Individual Return', taxYear: 2026, status, dueDate: null,
    extensionFiled: false, quotedFee: 275, documentsRequired: required, documentsDone: done,
    documentsNeededFromYou: neededFromYou, unreadMessages: 0, resultAmount: null, returnNeedsSignature: false, returnSignedAt: null };
}

function invoice(status: InvoiceStatus): PortalInvoice {
  return { id: 9, engagementId: 1, invoiceNumber: 'INV-1', serviceCode: '1040', taxYear: 2026, status, issuedOn: null, dueOn: null,
    overdue: false, lines: [], total: 275, amountPaid: 0, balance: 275, paidOn: null, paidWith: null };
}

const toSign: PortalEngagement = { ...e('READY_TO_FILE'), returnNeedsSignature: true, resultAmount: 1840 };

describe('portal logic', () => {
  it('folds eleven statuses into the steps a client sees', () => {
    expect(STAGES[stageIndex(e('LETTER_SENT'))]).toBe('Agreement');
    expect(STAGES[stageIndex(e('AWAITING_DOCS'))]).toBe('Documents');
    expect(STAGES[stageIndex(e('IN_REVIEW'))]).toBe('Preparation');
    expect(STAGES[stageIndex(e('REJECTED'))]).toBe('Preparation');
    expect(STAGES[stageIndex(toSign)]).toBe('Your approval');
    expect(STAGES[stageIndex(e('READY_TO_FILE'))]).toBe('Filing');
    expect(STAGES[stageIndex(e('FILED'), invoice('ISSUED'))]).toBe('Filing');
    expect(STAGES[stageIndex(e('ACCEPTED'), invoice('ISSUED'))]).toBe('Payment');
    expect(stageIndex(e('ACCEPTED'), invoice('PAID'))).toBe(STAGES.length);
    expect(stageIndex(e('ACCEPTED'))).toBe(STAGES.length);
  });

  it('asks to approve the finished return, then to pay once it is filed', () => {
    expect(actionFor(toSign)).toBe('approve');
    expect(actionFor(e('IN_PREP'), invoice('ISSUED'))).toBeNull();
    expect(actionFor(e('FILED'), invoice('ISSUED'))).toBe('pay');
    expect(actionFor(e('FILED'), invoice('PAID'))).toBeNull();
    expect(headline(e('ACCEPTED'), invoice('ISSUED'))).toContain('invoice');
    expect(headline(e('ACCEPTED'), invoice('PAID'))).toContain('Thank you');
  });

  it('gives a demo tip only when the next step is the firm\'s', () => {
    expect(demoTip(toSign)).toBeNull();
    expect(demoTip(e('AWAITING_DOCS', 1, 3))).toBeNull();
    expect(demoTip(e('IN_REVIEW'))).toContain('Reviewer');
    expect(demoTip(e('ACCEPTED'), invoice('PAID'))).toBeNull();
  });

  it('never talks about filing or signing a return for advisory work', () => {
    const plan = (status: EngagementStatus): PortalEngagement => ({ ...e(status), serviceCode: 'PLAN' });
    expect(stagesFor(plan('IN_PREP'))).toEqual(['Agreement', 'Documents', 'Our work', 'Payment']);
    expect(stageIndex(plan('IN_REVIEW'))).toBe(2);
    expect(stageIndex(plan('FILED'), invoice('ISSUED'))).toBe(3);
    expect(stageIndex(plan('FILED'), invoice('PAID'))).toBe(4);
    expect(headline(plan('FILED'), invoice('ISSUED'))).toBe('Our work is done. Your invoice is ready to pay.');
  });

  it('shows what needs the client first', () => {
    const list = [e('IN_PREP'), toSign, e('ACCEPTED')];
    expect(waitingForClientFirst(list, actionFor).map((x) => x.status)).toEqual(['READY_TO_FILE', 'IN_PREP', 'ACCEPTED']);
  });

  it('builds the note for the front desk and names the result', () => {
    expect(estimateDetails(['W-2 job', 'Rental property'], ' First year ')).toBe('W-2 job, Rental property\n\nFirst year');
    expect(estimateDetails([], '  ')).toBeNull();
    expect(resultLabel(10)).toBe('Your refund');
    expect(resultLabel(-10)).toBe('You owe the IRS');
    expect(resultLabel(0)).toContain('nothing owed');
  });

  it('asks for a signature or documents only when the client can act', () => {
    expect(actionFor(e('LETTER_SENT'))).toBe('sign');
    expect(actionFor(e('AWAITING_DOCS', 1, 3))).toBe('upload');
    expect(actionFor(e('AWAITING_DOCS', 3, 3))).toBeNull();
    expect(actionFor(e('AWAITING_DOCS', 1, 3, 0))).toBeNull();   // the rest is uploaded and waiting for review
    expect(actionFor(e('IN_PREP'))).toBeNull();
  });

  it('explains the status in plain language', () => {
    expect(headline(e('AWAITING_DOCS', 1, 3))).toBe('We need 2 more documents from you.');
    expect(headline(e('AWAITING_DOCS', 2, 3))).toBe('We need 1 more document from you.');
    expect(headline(e('AWAITING_DOCS', 1, 3, 0))).toBe('Thank you! We are checking the documents you sent.');
    expect(headline(e('REJECTED'))).toContain('no action needed');
  });
});
