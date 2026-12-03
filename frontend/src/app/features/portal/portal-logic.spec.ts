import { describe, expect, it } from 'vitest';
import { EngagementStatus, PortalEngagement } from '../../core/models';
import { actionFor, headline, stageIndex } from './portal-logic';

function e(status: EngagementStatus, done = 0, required = 3, neededFromYou = required - done): PortalEngagement {
  return { id: 1, serviceCode: '1040', serviceName: 'Individual Return', taxYear: 2026, status, dueDate: null,
    extensionFiled: false, quotedFee: 275, documentsRequired: required, documentsDone: done,
    documentsNeededFromYou: neededFromYou, unreadMessages: 0 };
}

describe('portal logic', () => {
  it('folds eleven statuses into five client steps', () => {
    expect(stageIndex('LETTER_SENT')).toBe(0);
    expect(stageIndex('AWAITING_DOCS')).toBe(1);
    expect(stageIndex('IN_REVIEW')).toBe(2);
    expect(stageIndex('REJECTED')).toBe(2);
    expect(stageIndex('FILED')).toBe(3);
    expect(stageIndex('ACCEPTED')).toBe(4);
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
