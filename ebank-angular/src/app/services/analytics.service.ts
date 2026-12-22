import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface BankAccountDto {
  id: number;
  accountNumber: string;
  balance: number;
  type: 'CURRENT' | 'SAVING';
  customerId: number;
}

export interface AccountOperationDto {
  id: number;
  accountId: number;
  accountNumber: string;
  type: 'CREDIT' | 'DEBIT';
  amount: number;
  description: string;
  operationDate: string;
}

export interface AccountAnalyticsDto {
  accountNumber: string;
  windowStart: string;
  windowEnd: string;
  operationCount: number;
  totalCredit: number;
  totalDebit: number;
  netAmount: number;
}

@Injectable({ providedIn: 'root' })
export class AnalyticsService {
  private http = inject(HttpClient);
  private base = 'http://localhost:9999';

  getAccounts(): Observable<BankAccountDto[]> {
    return this.http.get<BankAccountDto[]>(`${this.base}/accounts`);
  }

  addOperation(
    accountId: number,
    type: 'CREDIT' | 'DEBIT',
    amount: number,
    description: string
  ): Observable<AccountOperationDto> {
    return this.http.post<AccountOperationDto>(`${this.base}/accounts/${accountId}/operations`, {
      type,
      amount,
      description
    });
  }

  getAnalytics(minutes = 60): Observable<AccountAnalyticsDto[]> {
    return this.http.get<AccountAnalyticsDto[]>(`${this.base}/analytics?minutes=${minutes}`);
  }

  streamUrl(minutes = 60): string {
    return `${this.base}/analytics/stream?minutes=${minutes}`;
  }
}
