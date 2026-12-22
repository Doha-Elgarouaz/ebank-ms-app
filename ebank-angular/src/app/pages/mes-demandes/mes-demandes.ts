import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { CreditService } from '../../services/credit.service';
import { CreditRequest, TelegramLinkCode, TelegramLinkStatus } from '../../models/credit.model';

@Component({
  selector: 'app-mes-demandes',
  standalone: false,
  templateUrl: './mes-demandes.html'
})
export class MesDemandes implements OnInit, OnDestroy {
  private creditService = inject(CreditService);
  private timer?: ReturnType<typeof setInterval>;

  amount: number | null = null;
  durationMonths: number | null = null;

  step = signal<'form' | 'confirm'>('form');
  sending = signal(false);
  lastReference = signal<string | null>(null);
  error = signal<string | null>(null);
  demandes = signal<CreditRequest[]>([]);

  telegramStatus = signal<TelegramLinkStatus | null>(null);
  linkCode = signal<TelegramLinkCode | null>(null);
  telegramMessage = signal<string | null>(null);

  ngOnInit() {
    this.load();
    this.loadTelegramStatus();
    this.timer = setInterval(() => {
      this.load();
      this.loadTelegramStatus();
    }, 10000);
  }

  ngOnDestroy() {
    clearInterval(this.timer);
  }

  load() {
    this.creditService.mine().subscribe({
      next: list => this.demandes.set(list),
      error: err => this.error.set(this.message(err))
    });
  }

  loadTelegramStatus() {
    this.creditService.telegramStatus().subscribe({
      next: status => this.telegramStatus.set(status),
      error: () => {}
    });
  }

  generateCode() {
    this.telegramMessage.set(null);
    this.error.set(null);
    this.creditService.generateTelegramLinkCode().subscribe({
      next: res => {
        this.linkCode.set(res);
        this.telegramMessage.set('Envoyez la commande /lier ' + res.code + ' au chatbot Telegram.');
      },
      error: err => this.error.set(this.message(err))
    });
  }

  unlink() {
    this.creditService.unlinkTelegram().subscribe({
      next: () => {
        this.linkCode.set(null);
        this.telegramMessage.set('Compte Telegram dissocié.');
        this.loadTelegramStatus();
      },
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
