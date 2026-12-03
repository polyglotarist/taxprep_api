import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { EngagementStatus } from '../core/models';
import { StatusChip } from './status-chip';

function render(status: EngagementStatus): HTMLElement {
  const fixture = TestBed.createComponent(StatusChip);
  fixture.componentRef.setInput('status', status);
  fixture.detectChanges();
  return fixture.nativeElement.querySelector('.chip');
}

describe('StatusChip', () => {
  it('shows a readable label and a tone per stage', () => {
    expect(render('AWAITING_DOCS').textContent).toBe('Awaiting documents');
    expect(render('AWAITING_DOCS').classList).toContain('waiting');
    expect(render('IN_REVIEW').classList).toContain('active');
    expect(render('ACCEPTED').classList).toContain('done');
    expect(render('CANCELED').classList).toContain('bad');
    expect(render('DRAFT').classList).toContain('neutral');
  });
});
