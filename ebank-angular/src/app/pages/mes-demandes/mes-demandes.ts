import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { CreditService } from '../../services/credit.service';
import { CreditRequest } from '../../models/credit.model';

@Component({
  selector: 'app-mes-demandes',
  standalone: false,
  templateUrl: './mes-demandes.html'
})
export class MesDemandes implements OnInit {
  private creditService = inject(CreditService);

  amount: number | null = null;
  durationMonths: number | null = null;

  step = signal<'form' | 'confirm'>('form');
  sending = signal(false);
  lastReference = signal<string | null>(null);
  error = signal<string | null>(null);
  demandes = signal<CreditRequest[]>([]);

  ngOnInit() {
    this.load();
  }

  load() {
    this.creditService.mine().subscribe({
      next: list => this.demandes.set(list),
      error: err => this.error.set(this.message(err))
    });
  }

  review() {
    this.error.set(null);
    this.lastReference.set(null);
    if (!this.amount || !this.durationMonths) {
      this.error.set('Indiquez le montant et la durée.');
      return;
    }
    this.step.set('confirm');
  }

  cancel() {
    this.step.set('form');
  }

  confirm() {
    this.sending.set(true);
    this.creditService.create(this.amount!, this.durationMonths!).subscribe({
      next: demande => {
        this.lastReference.set(demande.reference);
        this.amount = null;
        this.durationMonths = null;
        this.step.set('form');
        this.sending.set(false);
        this.load();
      },
      error: err => {
        this.error.set(this.message(err));
        this.step.set('form');
        this.sending.set(false);
      }
    });
  }

  private message(err: HttpErrorResponse): string {
    return err.error?.message ?? `Erreur ${err.status}`;
  }
}
