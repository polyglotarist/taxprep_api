import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { catchError, map, of, startWith, Subject, switchMap } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { EngagementApi } from '../../core/engagement-api';
import { Engagement, STATUS_LABELS } from '../../core/models';
import { problemMessage } from '../../core/problem';
import { BoardFilter, columnsFor, dueState, groupByStatus, taxYears } from './board-logic';

interface LoadState {
  loading: boolean;
  engagements: Engagement[];
  error: string | null;
}

@Component({
  selector: 'app-board',
  imports: [
    DatePipe, FormsModule, RouterLink, MatCardModule, MatChipsModule, MatIconModule, MatSelectModule, MatSlideToggleModule,
    MatButtonModule, MatButtonToggleModule, MatProgressBarModule, MatTooltipModule,
  ],
  template: `
    <div class="page board-page">
      <div class="page-header">
        <h1>Engagement board</h1>
        <mat-form-field appearance="outline" subscriptSizing="dynamic" class="year">
          <mat-label>Tax year</mat-label>
          <mat-select [(ngModel)]="year" data-testid="year">
            <mat-option [value]="null">All years</mat-option>
            @for (y of years(); track y) { <mat-option [value]="y">{{ y }}</mat-option> }
          </mat-select>
        </mat-form-field>
        @if (isPreparer()) {
          <mat-slide-toggle [(ngModel)]="mineOnly" data-testid="mine">Only mine</mat-slide-toggle>
        }
        <mat-slide-toggle [(ngModel)]="showFinished">Show finished</mat-slide-toggle>
        <button mat-icon-button (click)="reload$.next()" matTooltip="Refresh"><mat-icon>refresh</mat-icon></button>
      </div>

      @if (state().loading) { <mat-progress-bar mode="indeterminate" /> }
      @if (state().error; as error) { <p class="error" role="alert">{{ error }}</p> }

      <div class="summary muted">
        {{ visibleCount() }} engagement(s)
        @if (overdueCount()) { · <span class="overdue-text">{{ overdueCount() }} overdue</span> }
      </div>

      <div class="columns">
        @for (column of columns(); track column) {
          <section class="column" [attr.data-status]="column">
            <header>
              <span>{{ labels[column] }}</span>
              <span class="count">{{ groups().get(column)?.length ?? 0 }}</span>
            </header>
            @for (e of groups().get(column); track e.id) {
              <mat-card appearance="outlined" class="card" [class]="'due-' + due(e)" [routerLink]="['/engagements', e.id]" data-testid="engagement-card">
                <div class="client">{{ e.clientName }}</div>
                <div class="service">
                  <span class="code">{{ e.serviceCode }}</span> · {{ e.taxYear }}
                  @if (e.extensionFiled) { <span class="ext" matTooltip="Extension filed">EXT</span> }
                </div>
                <div class="meta">
                  @if (e.dueDate) {
                    <span class="due" [matTooltip]="dueTooltip(e)">
                      <mat-icon inline>event</mat-icon>{{ e.dueDate | date: 'MMM d, y' }}
                    </span>
                  }
                  <span class="preparer" [matTooltip]="e.preparerEmail ?? 'No preparer assigned'">
                    <mat-icon inline>person</mat-icon>{{ initials(e.preparerEmail) }}
                  </span>
                </div>
              </mat-card>
            } @empty {
              <div class="empty muted">Nothing here</div>
            }
          </section>
        }
      </div>
    </div>
  `,
  styles: `
    .board-page { max-width: none; }
    .year { width: 150px; }
    .summary { margin: 8px 0 12px; }
    .overdue-text { color: var(--mat-sys-error); font-weight: 500; }
    .error { color: var(--mat-sys-error); }
    .columns { display: flex; gap: 12px; overflow-x: auto; padding-bottom: 12px; align-items: flex-start; }
    .column { flex: 0 0 210px; background: var(--mat-sys-surface-container); border-radius: 12px; padding: 8px; }
    .column header { display: flex; justify-content: space-between; font: var(--mat-sys-title-small); padding: 4px 6px 8px; }
    .count { background: var(--mat-sys-surface-container-highest); border-radius: 10px; padding: 0 8px; font-size: 12px; }
    .card { padding: 10px 12px; margin-bottom: 8px; border-left: 4px solid transparent; cursor: pointer; }
    .card:hover { background: var(--mat-sys-surface-container-low); }
    .card.due-overdue { border-left-color: var(--mat-sys-error); }
    .card.due-soon { border-left-color: #f9a825; }
    .client { font: var(--mat-sys-title-small); }
    .service { font-size: 13px; margin: 2px 0 6px; color: var(--mat-sys-on-surface-variant); }
    .code { font-weight: 500; color: var(--mat-sys-on-surface); }
    .ext { margin-left: 6px; font-size: 10px; font-weight: 600; padding: 1px 5px; border-radius: 4px;
           background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .meta { display: flex; justify-content: space-between; font-size: 12px; color: var(--mat-sys-on-surface-variant); }
    .meta mat-icon { margin-right: 2px; vertical-align: -2px; }
    .due-overdue .due { color: var(--mat-sys-error); font-weight: 500; }
    .empty { font-size: 12px; text-align: center; padding: 12px 0; }
  `,
})
export class Board {
  private readonly api = inject(EngagementApi);
  private readonly auth = inject(AuthService);

  protected readonly labels = STATUS_LABELS;
  protected readonly reload$ = new Subject<void>();
  protected readonly today = new Date().toISOString().slice(0, 10);

  protected readonly year = signal<number | null>(null);
  protected readonly mineOnly = signal(false);
  protected readonly showFinished = signal(false);
  protected readonly isPreparer = computed(() => this.auth.hasAnyRole('PREPARER'));

  protected readonly state = toSignal(
    this.reload$.pipe(
      startWith(undefined),
      switchMap(() =>
        this.api.list().pipe(
          map((page): LoadState => ({ loading: false, engagements: page.content, error: null })),
          startWith<LoadState>({ loading: true, engagements: [], error: null }),
          catchError((e) => of<LoadState>({ loading: false, engagements: [], error: problemMessage(e) })),
        ),
      ),
    ),
    { initialValue: { loading: true, engagements: [], error: null } as LoadState },
  );

  private readonly filter = computed<BoardFilter>(() => ({
    taxYear: this.year(),
    mineOnly: this.mineOnly(),
    myEmail: this.auth.user()?.email ?? null,
    showFinished: this.showFinished(),
  }));

  protected readonly years = computed(() => taxYears(this.state().engagements));
  protected readonly columns = computed(() => columnsFor(this.filter()));
  protected readonly groups = computed(() => groupByStatus(this.state().engagements, this.filter()));
  protected readonly visibleCount = computed(() => [...this.groups().values()].reduce((n, list) => n + list.length, 0));
  protected readonly overdueCount = computed(
    () => [...this.groups().values()].flat().filter((e) => dueState(e, this.today) === 'overdue').length,
  );

  protected due(e: Engagement) {
    return dueState(e, this.today);
  }

  protected dueTooltip(e: Engagement): string {
    const state = this.due(e);
    return state === 'overdue' ? 'Past due' : state === 'soon' ? 'Due within 30 days' : 'Due date';
  }

  /** The part of the email before the @, e.g. "preparer2". */
  protected initials(email: string | null): string {
    return email ? email.split('@')[0] : 'Unassigned';
  }
}
