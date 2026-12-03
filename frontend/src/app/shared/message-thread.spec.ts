import { TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { Message } from '../core/models';
import { MessageThread } from './message-thread';

const msg = (id: number, fromClient: boolean, body: string): Message => ({
  id, engagementId: 4, fromClient, senderName: fromClient ? 'Maria Lopez' : 'Sam Rivera', senderEmail: null, body,
  sentAt: '2027-02-01T15:00:00Z', readAt: null,
});

describe('MessageThread', () => {
  function render(side: 'staff' | 'client') {
    const fixture = TestBed.createComponent(MessageThread);
    fixture.componentRef.setInput('messages', [msg(1, false, 'Please send your ID'), msg(2, true, 'Will do')]);
    fixture.componentRef.setInput('side', side);
    fixture.detectChanges();
    return fixture;
  }

  it('puts my own messages on the right for each side', () => {
    const staff = render('staff').nativeElement.querySelectorAll('[data-testid=message]');
    expect(staff[0].classList).toContain('mine');
    expect(staff[1].classList).not.toContain('mine');

    const client = render('client').nativeElement.querySelectorAll('[data-testid=message]');
    expect(client[0].classList).not.toContain('mine');
    expect(client[1].classList).toContain('mine');
  });

  it('emits trimmed text and clears the draft', () => {
    const fixture = render('client');
    const sent: string[] = [];
    fixture.componentInstance.send.subscribe((t: string) => sent.push(t));
    const c = fixture.componentInstance as unknown as { draft: string; submit(): void };

    c.draft = '  Thanks!  ';
    c.submit();
    c.draft = '   ';
    c.submit();

    expect(sent).toEqual(['Thanks!']);
    expect(c.draft).toBe('   ');
  });
});
