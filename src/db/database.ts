import Dexie, {type Table} from 'dexie';
import type {Expense, ReceiptRecord, Wallet} from '../types/models';

export class CoinConquestDatabase extends Dexie {
  expenses!: Table<Expense, number>;
  wallets!: Table<Wallet, number>;
  receipts!: Table<ReceiptRecord, string>;

  constructor() {
    super('coin_conquest_db');
    this.version(1).stores({
      expenses: '++id, date, folder, walletId, isIncome, currency, createdAt',
      wallets: '++id, pocketId, name',
      receipts: 'id, createdAt',
    });
  }
}

export const db = new CoinConquestDatabase();
