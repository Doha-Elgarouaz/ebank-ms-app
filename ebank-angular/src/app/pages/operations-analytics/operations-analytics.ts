import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import {
  AccountAnalyticsDto,
  AnalyticsService,
  BankAccountDto
} from '../../services/analytics.service';

@Component({
  selector: 'app-operations-analytics',
  standalone: false,
  templateUrl: './operations-analytics.html'
})
export class OperationsAnalytics implements OnInit, OnDestroy {
  private analyticsService = inject(AnalyticsService);
  private eventSource?: EventSource;
  private pollTimer?: ReturnType<typeof setInterval>;

  accounts = signal<BankAccountDto[]>([]);
  stats = signal<AccountAnalyticsDto[]>([]);
  connected = signal(false);
  error = signal<string | null>(null);
  success = signal<string | null>(null);

  selectedAccountId = 1;
  opType: 'CREDIT' | 'DEBIT' = 'CREDIT';
  opAmount: number | null = 1500;
  opDescription = 'Versement démo';
  lookbackMinutes = 60;

  totalOps = computed(() => this.stats().reduce((s, r) => s + r.operationCount, 0));
  totalCredits = computed(() => this.stats().reduce((s, r) => s + r.totalCredit, 0));
  totalDebits = computed(() => this.stats().reduce((s, r) => s + r.totalDebit, 0));
  totalNet = computed(() => this.totalCredits() - this.totalDebits());

  ngOnInit() {
    this.loadAccounts();
    this.loadSnapshot();
    this.connectStream();
  }

  ngOnDestroy() {
    this.eventSource?.close();
    clearInterval(this.pollTimer);
  }

  loadAccounts() {
    this.analyticsService.getAccounts().subscribe({
      next: list => {
        this.accounts.set(list);
        if (list.length > 0 && !list.some(a => a.id === this.selectedAccountId)) {
          this.selectedAccountId = list[0].id;
        }
      },
      error: err => this.error.set(this.message(err))
    });
  }

  loadSnapshot() {
    this.analyticsService.getAnalytics(this.lookbackMinutes).subscribe({
      next: list => this.stats.set(list),
      error: () => {}
    });
  }

  connectStream() {
    this.eventSource?.close();
    clearInterval(this.pollTimer);
    try {
      const es = new EventSource(this.analyticsService.streamUrl(this.lookbackMinutes));
      es.onopen = () => this.connected.set(true);
      es.onmessage = event => {
        this.connected.set(true);
        try {
          const data: AccountAnalyticsDto[] = JSON.parse(event.data);
          this.stats.set(data);
        } catch {
          // ignore malformed keepalive
        }
      };
      es.onerror = () => {
        this.connected.set(false);
        es.close();
        this.pollTimer = setInterval(() => this.loadSnapshot(), 5000);
      };
      this.eventSource = es;
    } catch {
      this.connected.set(false);
      this.pollTimer = setInterval(() => this.loadSnapshot(), 5000);
    }
  }

  submitOperation() {
    this.error.set(null);
    this.success.set(null);
    if (!this.opAmount || this.opAmount <= 0) {
      this.error.set('Veuillez saisir un montant strictement positif.');
      return;
    }
    this.analyticsService
      .addOperation(Number(this.selectedAccountId), this.opType, this.opAmount, this.opDescription)
      .subscribe({
        next: op => {
          this.success.set(
            `Opération #${op.id} (${op.type} ${op.amount} DH sur ${op.accountNumber}) enregistrée et publiée sur Kafka.`
          );
          this.loadAccounts();
          setTimeout(() => this.loadSnapshot(), 1500);
        },
        error: err => this.error.set(this.message(err))
      });
  }

  private message(err: HttpErrorResponse): string {
    return err.error?.message ?? `Erreur ${err.status}`;
  }
}
