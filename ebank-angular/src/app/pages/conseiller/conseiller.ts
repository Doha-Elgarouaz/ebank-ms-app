import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { CreditService } from '../../services/credit.service';
import { CreditRequest } from '../../models/credit.model';

@Component({
  selector: 'app-conseiller',
  standalone: false,
  templateUrl: './conseiller.html'
})
export class Conseiller implements OnInit {
  private creditService = inject(CreditService);

  demandes = signal<CreditRequest[]>([]);
  error = signal<string | null>(null);
  message = signal<string | null>(null);
  reasons: Record<string, string> = {};

  ngOnInit() {
    this.load();
  }

  load() {
    this.creditService.all().subscribe({
      next: list => this.demandes.set(list),
      error: err => this.error.set(this.text(err))
    });
  }

  decide(d: CreditRequest, accepted: boolean) {
    this.error.set(null);
    this.message.set(null);
    const reason = (this.reasons[d.reference] ?? '').trim();
    if (!reason) {
      this.error.set('Le motif est obligatoire pour ' + d.reference + '.');
      return;
    }
    this.creditService.decide(d.reference, accepted, reason).subscribe({
      next: r => {
        this.message.set(r.reference + ' : ' + r.status);
        this.load();
      },
      error: err => this.error.set(this.text(err))
    });
  }

  private text(err: HttpErrorResponse): string {
    return err.error?.message ?? `Erreur ${err.status}`;
  }
}
