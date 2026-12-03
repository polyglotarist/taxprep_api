import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ClientApi } from '../../core/client-api';
import { Client } from '../../core/models';
import { ClientFormDialog } from './client-form-dialog';

describe('ClientFormDialog', () => {
  const api = { create: vi.fn(), update: vi.fn() };
  const ref = { close: vi.fn() };

  function open(client: Client | null = null) {
    TestBed.configureTestingModule({
      providers: [
        { provide: ClientApi, useValue: api },
        { provide: MatDialogRef, useValue: ref },
        { provide: MAT_DIALOG_DATA, useValue: client },
      ],
    });
    const fixture = TestBed.createComponent(ClientFormDialog);
    fixture.detectChanges();
    return fixture.componentInstance as unknown as { form: ClientFormDialog['form']; save(): void; error(): string | null };
  }

  beforeEach(() => {
    vi.resetAllMocks();
    TestBed.resetTestingModule();
  });

  it('sends trimmed values, upper-cases the state and turns blanks into null', () => {
    const dialog = open();
    api.create.mockReturnValue(of({ id: 9 }));
    dialog.form.patchValue({ firstName: ' Nina ', lastName: 'Brooks', email: 'nina@example.com', state: 'fl', taxIdLast4: '5566' });

    dialog.save();

    expect(api.create).toHaveBeenCalledWith(expect.objectContaining({
      clientType: 'INDIVIDUAL', firstName: 'Nina', state: 'FL', taxIdLast4: '5566', phone: null, businessName: null,
    }));
    expect(ref.close).toHaveBeenCalledWith({ id: 9 });
  });

  it('rejects the last-4 field unless it is exactly 4 digits', () => {
    const dialog = open();
    dialog.form.controls.taxIdLast4.setValue('123-45-6789');
    expect(dialog.form.controls.taxIdLast4.invalid).toBe(true);
    dialog.form.controls.taxIdLast4.setValue('6789');
    expect(dialog.form.controls.taxIdLast4.valid).toBe(true);
  });

  it('requires a business name for business clients', () => {
    const dialog = open();
    dialog.form.patchValue({ clientType: 'BUSINESS', firstName: 'Dev', lastName: 'Patel', email: 'dev@example.com' });

    dialog.save();

    expect(api.create).not.toHaveBeenCalled();
    expect(dialog.error()).toContain('Business name');
  });

  it('edits an existing client without ever showing its digits', () => {
    const existing = { id: 3, clientType: 'INDIVIDUAL', firstName: 'Maria', lastName: 'Lopez', email: 'maria@example.com',
      maskedTaxId: '***-**-4321' } as Client;
    const dialog = open(existing);
    api.update.mockReturnValue(of(existing));

    expect(dialog.form.controls.taxIdLast4.value).toBe('');
    dialog.save();

    expect(api.update).toHaveBeenCalledWith(3, expect.objectContaining({ firstName: 'Maria', taxIdLast4: null }));
  });
});
