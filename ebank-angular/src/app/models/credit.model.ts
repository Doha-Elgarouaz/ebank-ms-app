export type CreditStatus = 'EN_ATTENTE' | 'ACCEPTEE' | 'REFUSEE';

export interface CreditRequest {
  reference: string;
  clientId: string;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  channel: 'ANGULAR' | 'TELEGRAM';
  createdAt: string;
  decidedAt: string | null;
  reason: string | null;
}

export interface TelegramLinkCode {
  code: string;
  expiresAt: string;
}

export interface TelegramLinkStatus {
  linked: boolean;
  chatId: string | null;
  linkedAt: string | null;
}
