import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { CreditService } from '../../services/credit.service';
import { CreditRequest } from '../../models/credit.model';

@Component({
  selector: 'app-dashboard',
  standalone: false,
  templateUrl: './dashboard.html'
})
export class Dashboard implements OnInit, OnDestroy {
  private creditService = inject(CreditService);
  private timer?: ReturnType<typeof setInterval>;

  demandes = signal<CreditRequest[]>([]);
  from = signal('');
  to = signal('');

  filtered = computed(() => {
    const from = this.from() ? new Date(this.from() + 'T00:00:00') : null;
    const to = this.to() ? new Date(this.to() + 'T23:59:59') : null;
    return this.demandes().filter(d => {
      const created = new Date(d.createdAt);
      return (!from || created >= from) && (!to || created <= to);
    });
  });

  enAttente = computed(() => this.filtered().filter(d => d.status === 'EN_ATTENTE').length);
  acceptees = computed(() => this.filtered().filter(d => d.status === 'ACCEPTEE').length);
  refusees = computed(() => this.filtered().filter(d => d.status === 'REFUSEE').length);
  parAngular = computed(() => this.filtered().filter(d => d.channel === 'ANGULAR').length);
  parTelegram = computed(() => this.filtered().filter(d => d.channel === 'TELEGRAM').length);

  delaiMoyen = computed(() => {
    const traitees = this.filtered().filter(d => d.decidedAt);
    if (traitees.length === 0) {
      return '-';
    }
    const totalMs = traitees.reduce(
      (sum, d) => sum + (new Date(d.decidedAt!).getTime() - new Date(d.createdAt).getTime()), 0);
    return this.duree(totalMs / traitees.length);
  });

  ngOnInit() {
    this.load();
    this.timer = setInterval(() => this.load(), 10000);
  }

  ngOnDestroy() {
    clearInterval(this.timer);
  }

  load() {
    this.creditService.all().subscribe(list => this.demandes.set(list));
  }

  private duree(ms: number): string {
    const minutes = Math.round(ms / 60000);
    if (minutes < 60) {
      return minutes + ' min';
    }
    const heures = Math.floor(minutes / 60);
    if (heures < 24) {
      return heures + ' h ' + (minutes % 60) + ' min';
    }
    return Math.floor(heures / 24) + ' j ' + (heures % 24) + ' h';
  }
}
