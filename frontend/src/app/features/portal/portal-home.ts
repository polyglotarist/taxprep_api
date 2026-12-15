import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { forkJoin } from 'rxjs';
import { DOCUMENT_TYPE_LABELS, Message, PortalAppointment, PortalDocument, PortalEngagement, PortalEstimate, PortalInvoice, PortalProfile } from '../../core/models';
import { EstimateApi } from '../../core/estimate-api';
import { PortalApi } from '../../core/portal-api';
import { firmDay, firmTime, FIRM_ZONE_LABEL, nextBusinessDay } from '../../core/firm-time';
import { MessageThread } from '../../shared/message-thread';
import { SlotPicker } from '../../shared/slot-picker';
import { MatSelectModule } from '@angular/material/select';
import { Notify } from '../../shared/notify';
import { EstimatesPanel } from './estimates-panel';
import { PayBox } from './pay-box';
import { actionFor, demoTip, headline, isAdvisory, resultLabel, stageIndex, stagesFor, waitingForClientFirst } from './portal-logic';
import { samplePdf } from './sample-file';
import { DemoInfoService } from '../../core/demo-info';


interface Booking {
  day: string;
  minutes: number;
  topic: string;
  chosen: string | null;
  slots: string[];
  loading: boolean;
}

@Component({
  selector: 'app-portal-home',
  imports: [CurrencyPipe, DatePipe, FormsModule, MatCardModule, MatButtonModule, MatIconModule, MatExpansionModule,
    MatFormFieldModule, MatInputModule, MatProgressBarModule, MessageThread, SlotPicker, MatSelectModule, EstimatesPanel, PayBox],
  template: `
    <div class="page portal">
      @if (!profile()) { <mat-progress-bar mode="indeterminate" /> }
      @if (profile(); as me) {
        @if (engagements().length) {
          <h1 class="hello">Hello, {{ me.firstName }}</h1>
          <p class="muted">Here is where each of your returns stands and anything we need from you.</p>
        } @else {
          <h1 class="hello">Welcome, {{ me.firstName }}</h1>
          <p class="muted">Tell us what you need, we reply with a price, and you decide. You pay only after the work is done.</p>
        }
        <app-estimates-panel [estimates]="estimates()" [newClient]="!engagements().length" [preselect]="service()" (changed)="load()" />
      }

      @if (appointments().length) {
        <mat-card appearance="outlined" class="engagement appts" data-testid="portal-appointments">
          <div class="name">Your appointments</div>
          @for (a of appointments(); track a.id) {
            <div class="appt-row" data-testid="portal-appointment">
              <mat-icon>event</mat-icon>
              <div class="grow">
                <strong>{{ day(a.startsAt) }}, {{ time(a.startsAt) }}–{{ time(a.endsAt) }} {{ zone }}</strong>
                <div class="muted small">with {{ a.preparerName }} · {{ a.topic }}</div>
              </div>
              <button mat-button (click)="cancelAppointment(a)" data-testid="portal-cancel">Cancel</button>
            </div>
          }
        </mat-card>
      }

      <input #picker type="file" accept="application/pdf,image/jpeg,image/png" hidden (change)="upload($event)" />

      @for (e of ordered(); track e.id) {
        <mat-card appearance="outlined" class="engagement" data-testid="portal-engagement">
          <div class="top">
            <div>
              <div class="name">{{ e.taxYear }} · {{ e.serviceName }}</div>
              <div class="muted small">
                @if (e.dueDate) { Due {{ e.dueDate | date: 'MMMM d, y' }}@if (e.extensionFiled) { (extended)} · }
                Fee {{ e.quotedFee | currency }}
              </div>
            </div>
          </div>

          <ol class="stepper" [attr.aria-label]="'Progress: ' + (stages(e)[stage(e)] ?? 'done')">
            @for (s of stages(e); track s; let i = $index) {
              <li [class.done]="i < stage(e)" [class.current]="i === stage(e)">
                <span class="dot">@if (i < stage(e)) { <mat-icon>check</mat-icon> } @else { {{ i + 1 }} }</span>
                <span class="label">{{ s }}</span>
              </li>
            }
          </ol>

          <p class="headline" [class.attention]="action(e)" data-testid="headline">{{ headline(e) }}</p>

          @if (action(e) === 'sign') {
            <div class="sign">
              <div class="letter">
                <strong>Engagement letter</strong>
                <p>We will {{ isAdvisory(e.serviceCode) ? 'provide' : 'prepare' }} your {{ e.taxYear }} {{ e.serviceName }} from the information and documents you give us, for a fee of
                  {{ e.quotedFee | currency }}. If the work turns out to be more than we agreed, we ask you before we continue.</p>
                <p>You are responsible for giving us complete and correct information. We keep it confidential.
                  @if (isAdvisory(e.serviceCode)) { The fee is due when the work is done. }
                  @else { We file nothing until you have seen the result and signed the return. The fee is due after filing. }</p>
              </div>
              <p class="small">Typing your full name is your signature under this letter.</p>
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-label>Your full name</mat-label>
                <input matInput [(ngModel)]="signature[e.id]" [placeholder]="(profile()?.firstName ?? '') + ' ' + (profile()?.lastName ?? '')"
                       data-testid="signature" />
              </mat-form-field>
              <button mat-flat-button [disabled]="!signature[e.id]?.trim()" (click)="sign(e)" data-testid="sign">Sign</button>
            </div>
          }

          @if (action(e) === 'approve') {
            <div class="sign" data-testid="approve-return">
              <div class="result">
                <div class="small">{{ resultLabel(e.resultAmount ?? 0) }}</div>
                @if (e.resultAmount) { <div class="amount" [class.owed]="e.resultAmount < 0" data-testid="result">{{ abs(e.resultAmount) | currency }}</div> }
              </div>
              <p class="small">By typing your full name you confirm that the information you gave us is true and complete, and you allow us to
                file this return. Not sure about something? Write to us under Messages first.</p>
              <mat-form-field appearance="outline" subscriptSizing="dynamic">
                <mat-label>Your full name</mat-label>
                <input matInput [(ngModel)]="signature[e.id]" [placeholder]="(profile()?.firstName ?? '') + ' ' + (profile()?.lastName ?? '')"
                       data-testid="return-signature" />
              </mat-form-field>
              <button mat-flat-button [disabled]="!signature[e.id]?.trim()" (click)="signReturn(e)" data-testid="sign-return">Sign and file</button>
            </div>
          } @else if (e.resultAmount !== null && e.returnSignedAt) {
            <p class="muted small">{{ resultLabel(e.resultAmount) }}@if (e.resultAmount) {: {{ abs(e.resultAmount) | currency }}} · signed {{ e.returnSignedAt | date: 'MMMM d, y' }}</p>
          }

          @if (action(e) === 'pay') { <app-pay-box [invoice]="invoiceOf(e)!" (paid)="load()" /> }

          @if (limits.info()?.demo && tip(e); as t) {
            <p class="tip" data-testid="demo-tip"><mat-icon>science</mat-icon><span>Next in the demo: {{ t }} Then come back with your own login.</span></p>
          }

          @if (e.documentsRequired > 0 || e.status === 'SIGNED' || e.status === 'AWAITING_DOCS') {
            <mat-expansion-panel [expanded]="action(e) === 'upload'" (opened)="loadDocuments(e)" class="docs">
              <mat-expansion-panel-header>
                <mat-panel-title>Documents</mat-panel-title>
                <mat-panel-description>{{ e.documentsDone }} of {{ e.documentsRequired }} required done</mat-panel-description>
              </mat-expansion-panel-header>
              @for (d of documents()[e.id] ?? []; track d.id) {
                <div class="doc" [class]="'s-' + d.status" data-testid="portal-document">
                  <mat-icon class="state">{{ icon(d) }}</mat-icon>
                  <div class="body">
                    <div class="title">{{ typeLabels[d.documentType] }} @if (!d.required) { <span class="optional">if you have it</span> }</div>
                    <div class="muted small">{{ d.description }}</div>
                    @if (d.status === 'REJECTED') { <div class="reason">Please upload again: {{ d.rejectionReason }}</div> }
                    @if (d.fileName && d.status !== 'REJECTED') {
                      <button mat-button class="file" (click)="api.download(d)"><mat-icon>attach_file</mat-icon>{{ d.fileName }}</button>
                    }
                  </div>
                  <div class="right">
                    @switch (d.status) {
                      @case ('ACCEPTED') { <span class="ok">Received, thank you</span> }
                      @case ('WAIVED') { <span class="muted">Not needed</span> }
                      @case ('RECEIVED') { <span class="muted">Waiting for review</span> }
                      @default {
                        <button mat-stroked-button (click)="pick(e, d, picker)" data-testid="portal-upload"><mat-icon>upload</mat-icon>Upload</button>
                        @if (limits.info()?.demo) {
                          <button mat-button (click)="uploadSample(d)" data-testid="portal-sample">Use a sample file</button>
                        }
                      }
                    }
                  </div>
                </div>
              }
              <p class="muted small">PDF, JPEG or PNG, up to {{ limits.maxUploadMb() }} MB. A clear phone photo is fine.</p>
            </mat-expansion-panel>
          }
          @if (e.status !== 'ACCEPTED') {
            <mat-expansion-panel class="docs" (opened)="openBooking(e)" data-testid="portal-booking">
              <mat-expansion-panel-header>
                <mat-panel-title>Book a call</mat-panel-title>
                <mat-panel-description>With your preparer, 30 or 60 minutes</mat-panel-description>
              </mat-expansion-panel-header>
              @if (booking()[e.id]; as b) {
                <div class="book-row">
                  <mat-form-field appearance="outline" subscriptSizing="dynamic">
                    <mat-label>Day</mat-label>
                    <input matInput type="date" [ngModel]="b.day" (ngModelChange)="setBooking(e, { day: $event })" data-testid="portal-day" />
                  </mat-form-field>
                  <mat-form-field appearance="outline" subscriptSizing="dynamic">
                    <mat-label>Length</mat-label>
                    <mat-select [ngModel]="b.minutes" (ngModelChange)="setBooking(e, { minutes: $event })">
                      <mat-option [value]="30">30 minutes</mat-option>
                      <mat-option [value]="60">60 minutes</mat-option>
                    </mat-select>
                  </mat-form-field>
                </div>
                <app-slot-picker [slots]="b.slots" [loading]="b.loading" [chosen]="b.chosen" (chosenChange)="setBooking(e, { chosen: $event }, false)" />
                <div class="book-row">
                  <mat-form-field appearance="outline" subscriptSizing="dynamic" class="grow">
                    <mat-label>What would you like to talk about?</mat-label>
                    <input matInput [ngModel]="b.topic" (ngModelChange)="setBooking(e, { topic: $event }, false)" maxlength="200" data-testid="portal-topic" />
                  </mat-form-field>
                  <button mat-flat-button [disabled]="!b.chosen" (click)="bookCall(e)" data-testid="portal-book">Book</button>
                </div>
              }
            </mat-expansion-panel>
          }
          <mat-expansion-panel class="docs" (opened)="loadMessages(e)" data-testid="portal-messages">
            <mat-expansion-panel-header>
              <mat-panel-title>Messages</mat-panel-title>
              <mat-panel-description>
                @if (e.unreadMessages) { <span class="unread">{{ e.unreadMessages }} new</span> } @else { Questions? Write to us here }
              </mat-panel-description>
            </mat-expansion-panel-header>
            <app-message-thread [messages]="messages()[e.id] ?? []" side="client" [sending]="sending()"
                                emptyHint="Ask us anything about this return." (send)="sendMessage(e, $event)" />
          </mat-expansion-panel>
        </mat-card>
      }

      @if (invoices().length) {
        <h2>Invoices</h2>
        @for (i of invoices(); track i.id) {
          <mat-card appearance="outlined" class="invoice" data-testid="portal-invoice">
            <div class="top">
              <div>
                <div class="name">{{ i.invoiceNumber }} · {{ i.taxYear }} {{ i.serviceCode }}</div>
                <div class="muted small">Issued {{ i.issuedOn | date }} · due {{ i.dueOn | date }}</div>
              </div>
              <span class="spacer"></span>
              @if (i.status === 'PAID') { <span class="paid">Paid</span> }
              @else { <span class="due" [class.overdue]="i.overdue">{{ i.balance | currency }} due</span> }
            </div>
            @for (l of i.lines; track $index) {
              <div class="line"><span>{{ l.description }}</span><span>{{ l.amount | currency }}</span></div>
            }
            <div class="line total"><span>Total</span><span>{{ i.total | currency }}</span></div>
            @if (i.status === 'PAID') {
              <div class="line muted" data-testid="receipt"><span>Paid {{ i.paidOn | date: 'MMMM d, y' }} · {{ i.paidWith }}</span><span>{{ i.amountPaid | currency }}</span></div>
            } @else if (i.amountPaid > 0) { <div class="line muted"><span>Paid so far</span><span>{{ i.amountPaid | currency }}</span></div> }
            @if (i.status === 'ISSUED' && !paidAbove(i)) { <app-pay-box [invoice]="i" (paid)="load()" /> }
          </mat-card>
        }
      }
    </div>
  `,
  styles: `
    .portal { max-width: 880px; }
    .hello { font: var(--mat-sys-headline-medium); margin: 8px 0 4px; }
    h2 { font: var(--mat-sys-title-large); margin-top: 32px; }
    .engagement, .invoice { padding: 20px 24px; margin-top: 16px; }
    .top { display: flex; align-items: center; gap: 12px; }
    .name { font: var(--mat-sys-title-medium); }
    .small { font-size: 13px; }
    .stepper { display: flex; list-style: none; padding: 0; margin: 20px 0 8px; }
    .stepper li { flex: 1; display: flex; flex-direction: column; align-items: center; position: relative; font-size: 12px;
                  color: var(--mat-sys-on-surface-variant); }
    .stepper li:not(:first-child)::before { content: ''; position: absolute; top: 14px; right: 50%; width: 100%; height: 2px;
                  background: var(--mat-sys-outline-variant); z-index: 0; }
    .stepper li.done:not(:first-child)::before, .stepper li.current:not(:first-child)::before { background: var(--mat-sys-primary); }
    .dot { width: 28px; height: 28px; border-radius: 50%; display: grid; place-items: center; z-index: 1; font-weight: 600;
           background: var(--mat-sys-surface-container-highest); }
    .dot mat-icon { font-size: 18px; width: 18px; height: 18px; }
    .done .dot { background: var(--mat-sys-primary); color: var(--mat-sys-on-primary); }
    .current .dot { background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); outline: 2px solid var(--mat-sys-primary); }
    .current .label { color: var(--mat-sys-on-surface); font-weight: 600; }
    .label { margin-top: 6px; }
    .headline { font: var(--mat-sys-body-large); margin: 16px 0 8px; }
    .headline.attention { color: var(--mat-sys-primary); font-weight: 500; }
    .sign { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; padding: 12px 16px; border-radius: 12px;
            background: var(--mat-sys-primary-container); }
    .sign p { flex-basis: 100%; margin: 0; }
    .sign mat-form-field { flex: 1; min-width: 220px; }
    .letter { flex-basis: 100%; padding: 12px 16px; border-radius: 8px; background: var(--mat-sys-surface); color: var(--mat-sys-on-surface); line-height: 1.5; }
    .letter p { margin: 8px 0 0; }
    .result { flex-basis: 100%; }
    .amount { font: var(--mat-sys-headline-large); color: #1b5e20; }
    .amount.owed { color: inherit; }
    .tip { display: flex; gap: 8px; margin: 12px 0 0; padding: 10px 12px; border-radius: 8px; font-size: 13px; background: #fff3cd; color: #5c4400; }
    .tip mat-icon { flex: none; font-size: 18px; width: 18px; height: 18px; }
    app-pay-box { display: block; margin: 12px 0; }
    .docs { margin-top: 12px; box-shadow: none; border: 1px solid var(--mat-sys-outline-variant); }
    .doc { display: flex; gap: 12px; align-items: flex-start; padding: 10px 0; border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .body { flex: 1; }
    .title { font-weight: 500; }
    .optional { font-size: 11px; font-weight: 400; margin-left: 6px; padding: 0 6px; border-radius: 8px; background: var(--mat-sys-surface-container-high); }
    .reason { color: var(--mat-sys-error); font-size: 13px; }
    .file { margin-left: -12px; }
    .right { width: 170px; text-align: right; font-size: 13px; }
    .ok { color: #2e7d32; }
    @media (max-width: 599px) {
      .stepper { margin-bottom: 36px; }
      .stepper li { min-width: 0; }
      .label { display: none; }
      .current .label { display: block; position: absolute; top: 30px; white-space: nowrap; }
      .stepper li:first-child .label { left: 0; }
      .stepper li:last-child .label { right: 0; }
      .doc { flex-wrap: wrap; row-gap: 4px; }
      .body { flex-basis: calc(100% - 36px); }
      .right { width: auto; flex-basis: 100%; padding-left: 36px; text-align: left; }
      .sign mat-form-field { min-width: 0; flex-basis: 100%; }
    }
    .state { color: var(--mat-sys-outline); }
    .s-ACCEPTED .state, .s-WAIVED .state { color: #2e7d32; }
    .s-RECEIVED .state { color: var(--mat-sys-primary); }
    .s-REJECTED .state { color: var(--mat-sys-error); }
    .line { display: flex; justify-content: space-between; padding: 4px 0; font-size: 14px; }
    .line.total { font-weight: 600; border-top: 1px solid var(--mat-sys-outline-variant); margin-top: 6px; padding-top: 8px; }
    .paid { color: #2e7d32; font-weight: 600; }
    .appts .appt-row { display: flex; align-items: center; gap: 12px; padding: 8px 0; border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .appts mat-icon { color: var(--mat-sys-primary); }
    .grow { flex: 1; }
    .book-row { display: flex; gap: 12px; align-items: center; margin: 8px 0; }
    .unread { color: var(--mat-sys-on-error); background: var(--mat-sys-error); padding: 0 8px; border-radius: 10px; font-size: 12px; }
    .due { font-weight: 600; }
    .due.overdue { color: var(--mat-sys-error); }
  `,
})
export class PortalHome {
  protected readonly api = inject(PortalApi);
  private readonly notify = inject(Notify);
  /** Upload limit from the server (smaller on the public demo). */
  protected readonly limits = inject(DemoInfoService);

  protected readonly stages = stagesFor;
  protected readonly isAdvisory = isAdvisory;
  protected readonly typeLabels = DOCUMENT_TYPE_LABELS;
  protected readonly profile = signal<PortalProfile | null>(null);
  protected readonly engagements = signal<PortalEngagement[]>([]);
  protected readonly invoices = signal<PortalInvoice[]>([]);
  protected readonly documents = signal<Record<number, PortalDocument[]>>({});
  protected readonly messages = signal<Record<number, Message[]>>({});
  protected readonly appointments = signal<PortalAppointment[]>([]);
  protected readonly booking = signal<Record<number, Booking>>({});
  protected readonly day = firmDay;
  protected readonly time = firmTime;
  protected readonly zone = FIRM_ZONE_LABEL;
  protected readonly sending = signal(false);
  protected signature: Record<number, string> = {};
  private target: { engagement: PortalEngagement; document: PortalDocument } | null = null;

  private readonly estimateApi = inject(EstimateApi);
  protected readonly estimates = signal<PortalEstimate[]>([]);
  /** ?service=1040: picked on the public price list before signing up. */
  readonly service = input<string>();

  protected readonly invoiceOf = (e: PortalEngagement) => this.invoices().find((i) => i.engagementId === e.id);
  protected readonly stage = (e: PortalEngagement) => stageIndex(e, this.invoiceOf(e));
  protected readonly action = (e: PortalEngagement) => actionFor(e, this.invoiceOf(e));
  protected readonly headline = (e: PortalEngagement) => headline(e, this.invoiceOf(e));
  protected readonly tip = (e: PortalEngagement) => demoTip(e, this.invoiceOf(e));
  protected readonly ordered = computed(() => waitingForClientFirst(this.engagements(), this.action));
  protected readonly resultLabel = resultLabel;
  protected readonly abs = Math.abs;

  constructor() {
    this.load();
  }

  protected load(): void {
    forkJoin({ me: this.api.me(), engagements: this.api.engagements(), invoices: this.api.invoices(),
      appointments: this.api.appointments(), estimates: this.estimateApi.mine() }).subscribe({
      next: ({ me, engagements, invoices, appointments, estimates }) => {
        this.estimates.set(estimates);
        this.appointments.set(appointments);
        this.profile.set(me);
        this.engagements.set(engagements);
        this.invoices.set(invoices);
        for (const e of engagements) {
          if (this.documents()[e.id] || actionFor(e) === 'upload') this.loadDocuments(e, true);
        }
      },
      error: (e) => this.notify.error(e),
    });
  }

  protected loadDocuments(e: PortalEngagement, force = false): void {
    if (this.documents()[e.id] && !force) return;
    this.api.documents(e.id).subscribe((docs) => this.documents.update((all) => ({ ...all, [e.id]: docs })));
  }

  protected openBooking(e: PortalEngagement): void {
    if (!this.booking()[e.id]) {
      this.setBooking(e, { day: nextBusinessDay(), minutes: 30, topic: '', chosen: null, slots: [], loading: true });
    }
  }

  /** Updates the booking form of one return; a new day or length reloads the free times. */
  protected setBooking(e: PortalEngagement, change: Partial<Booking>, reloadSlots = true): void {
    const current = this.booking()[e.id] ?? { day: nextBusinessDay(), minutes: 30, topic: '', chosen: null, slots: [], loading: false };
    const next: Booking = { ...current, ...change, ...(reloadSlots ? { chosen: null, loading: true } : {}) };
    this.booking.update((all) => ({ ...all, [e.id]: next }));
    if (reloadSlots && next.day) {
      this.api.slots(e.id, next.day, next.minutes).subscribe({
        next: (slots) => this.booking.update((all) => ({ ...all, [e.id]: { ...all[e.id], slots, loading: false } })),
        error: () => this.booking.update((all) => ({ ...all, [e.id]: { ...all[e.id], slots: [], loading: false } })),
      });
    }
  }

  protected bookCall(e: PortalEngagement): void {
    const b = this.booking()[e.id];
    this.api.book(e.id, b.chosen!, b.minutes, b.topic.trim() || 'Questions about my return').subscribe({
      next: (a) => {
        this.notify.ok(`Booked: ${firmDay(a.startsAt)}, ${firmTime(a.startsAt)} ${FIRM_ZONE_LABEL}`);
        this.setBooking(e, { topic: '' });   // fresh form; the free times reload without the one just taken
        this.load();
      },
      error: (err) => { this.notify.error(err); this.setBooking(e, {}); },
    });
  }

  protected cancelAppointment(a: PortalAppointment): void {
    this.api.cancelAppointment(a.id).subscribe({
      next: () => { this.notify.ok('Appointment canceled'); this.load(); },
      error: (err) => this.notify.error(err),
    });
  }

  protected loadMessages(e: PortalEngagement): void {
    this.api.messages(e.id).subscribe((list) => {
      this.messages.update((all) => ({ ...all, [e.id]: list }));
      this.engagements.update((list2) => list2.map((x) => (x.id === e.id ? { ...x, unreadMessages: 0 } : x)));
    });
  }

  protected sendMessage(e: PortalEngagement, body: string): void {
    this.sending.set(true);
    this.api.sendMessage(e.id, body).subscribe({
      next: (m) => {
        this.messages.update((all) => ({ ...all, [e.id]: [...(all[e.id] ?? []), m] }));
        this.sending.set(false);
      },
      error: (err) => { this.sending.set(false); this.notify.error(err); },
    });
  }

  protected icon(d: PortalDocument): string {
    return { REQUESTED: 'radio_button_unchecked', RECEIVED: 'pending', ACCEPTED: 'check_circle', REJECTED: 'error', WAIVED: 'do_not_disturb_on' }[d.status];
  }

  protected sign(e: PortalEngagement): void {
    this.api.sign(e.id, this.signature[e.id]).subscribe({
      next: () => { this.signature[e.id] = ''; this.notify.ok('Thank you, your engagement letter is signed'); this.load(); },
      error: (err) => this.notify.error(err),
    });
  }

  protected signReturn(e: PortalEngagement): void {
    this.api.signReturn(e.id, this.signature[e.id]).subscribe({
      next: () => { this.signature[e.id] = ''; this.notify.ok('Thank you, your return is signed. We will file it now'); this.load(); },
      error: (err) => this.notify.error(err),
    });
  }

  /** The pay box is already in the return's own card when paying is the client's next step. */
  protected paidAbove(i: PortalInvoice): boolean {
    return this.engagements().some((e) => e.id === i.engagementId && this.action(e) === 'pay');
  }

  protected uploadSample(document: PortalDocument): void {
    this.send(document, samplePdf(DOCUMENT_TYPE_LABELS[document.documentType]));
  }

  protected pick(engagement: PortalEngagement, document: PortalDocument, picker: HTMLInputElement): void {
    this.target = { engagement, document };
    picker.value = '';
    picker.click();
  }

  protected upload(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    const target = this.target;
    if (!file || !target) return;
    if (file.size > this.limits.maxUploadMb() * 1024 * 1024) {
      this.notify.error({ error: { detail: `Files can be at most ${this.limits.maxUploadMb()} MB` } });
      return;
    }
    this.send(target.document, file);
  }

  private send(document: PortalDocument, file: File): void {
    this.api.upload(document.id, file).subscribe({
      next: () => { this.notify.ok('Uploaded, thank you'); this.load(); },
      error: (err) => this.notify.error(err),
    });
  }
}
