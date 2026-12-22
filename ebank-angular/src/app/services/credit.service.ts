import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CreditRequest, TelegramLinkCode, TelegramLinkStatus } from '../models/credit.model';

@Injectable({ providedIn: 'root' })
export class CreditService {
  private http = inject(HttpClient);
  private api = 'http://localhost:9999/credits';

  create(amount: number, durationMonths: number): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(this.api, { amount, durationMonths });
  }

  mine(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${this.api}/mine`);
  }

  all(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(this.api);
  }

  decide(reference: string, accepted: boolean, reason: string): Observable<CreditRequest> {
    return this.http.put<CreditRequest>(`${this.api}/${reference}/decision`, { accepted, reason });
  }

  telegramStatus(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>(`${this.api}/telegram/link`);
  }

  generateTelegramLinkCode(): Observable<TelegramLinkCode> {
    return this.http.post<TelegramLinkCode>(`${this.api}/telegram/link-code`, {});
  }

  unlinkTelegram(): Observable<void> {
    return this.http.delete<void>(`${this.api}/telegram/link`);
  }
}
