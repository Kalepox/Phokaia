export type Customer = {
  customerCode: string;
  name: string;
  surname: string;
};

export type Account = {
  accountCode: string;
  customerCode: string;
  currencyType: string;
  balance: number;
};

export type TransactionStatus = 'PENDING' | 'COMPLETED' | 'FAILED';

export type Transaction = {
  transactionId: string;
  fromAccountCode: string;
  toAccountCode: string;
  amount: number;
  status: TransactionStatus;
  failureReason: string | null;
  createdAt: string;   // JSON has no date type: Instant arrives as an ISO string
  updatedAt: string;
};

export type NotificationType = 'TRANSFER_SENT' | 'TRANSFER_RECEIVED' | 'TRANSFER_FAILED';

export type Notification = {
  id: number;
  accountCode: string;
  transactionId: string;
  type: NotificationType;
  message: string;
  createdAt: string;
};
