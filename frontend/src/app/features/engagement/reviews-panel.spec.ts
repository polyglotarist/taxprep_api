import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { ReviewRound } from '../../core/models';
import { ReviewsPanel } from './reviews-panel';

const round = (n: number, decision: ReviewRound['decision'], comments: string | null): ReviewRound => ({
  id: n, engagementId: 6, round: n, submittedBy: 'preparer@taxprep.test', submittedAt: '2027-03-01T10:00:00Z',
  decision, reviewedBy: decision ? 'reviewer@taxprep.test' : null, comments, decidedAt: decision ? '2027-03-01T12:00:00Z' : null,
});

describe('ReviewsPanel', () => {
  it('lists every round with its outcome and the reviewer comments', () => {
    const fixture = TestBed.createComponent(ReviewsPanel);
    fixture.componentRef.setInput('rounds', [round(1, 'RETURNED', 'Wrong K-1 percentage'), round(2, null, null)]);
    fixture.detectChanges();
    const rounds = fixture.nativeElement.querySelectorAll('[data-testid=review-round]');

    expect(rounds.length).toBe(2);
    expect(rounds[0].textContent).toContain('Sent back');
    expect(rounds[0].textContent).toContain('Wrong K-1 percentage');
    expect(rounds[1].textContent).toContain('Waiting for review');
  });
});
