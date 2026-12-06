import type { Account, Customer, Notification, Transaction } from './types';

// The error body our services send (RFC 9457 ProblemDetail, built by GlobalExceptionHandler)
type ProblemDetail = {
  title?: string;
  detail?: string;
  errors?: Record<string, string>;   // only on validation errors: field name → message
};

// Turns a ProblemDetail into one readable line, e.g. "Request validation failed: amount must be greater than 0"
function describe(problem: ProblemDetail | null, status: number): string {
  if (!problem) {
    return status === 502 || status === 503
      ? 'Service unavailable: is the backend running?'
      : `Request failed (${status})`;
  }
  const fieldErrors = problem.errors
    ? Object.entries(problem.errors).map(([field, message]) => `${field} ${message}`).join(', ')
    : '';
  const base = problem.detail ?? problem.title ?? `Request failed (${status})`;
  return fieldErrors ? `${base}: ${fieldErrors}` : base;
}

// Calls the backend through the gateway; throws a readable Error if it answers with an error
async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const response = await fetch(`/api${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  if (!response.ok) {
    const problem = await response.json().catch(() => null);
    throw new Error(describe(problem, response.status));
  }
  return response.json();
}

// account-service

export function createCustomer(name: string, surname: string) {
  return request<Customer>('/customers', { method: 'POST', body: JSON.stringify({ name, surname }) });
}

export function getAccounts(customerCode: string) {
  return request<Account[]>(`/accounts?customerCode=${encodeURIComponent(customerCode)}`);
}

export function openAccount(customerCode: string, currencyType: string) {
  return request<Account>('/accounts', { method: 'POST', body: JSON.stringify({ customerCode, currencyType }) });
}

export function deposit(accountCode: string, amount: number) {
  return request<Account>(`/accounts/${encodeURIComponent(accountCode)}/deposit`, {
    method: 'POST',
    body: JSON.stringify({ amount }),
  });
}

// transaction-service

export function requestTransfer(fromAccountCode: string, toAccountCode: string, amount: number) {
  return request<Transaction>('/transactions/transfer', {
    method: 'POST',
    body: JSON.stringify({ fromAccountCode, toAccountCode, amount }),
  });
}

export function getTransaction(transactionId: string) {
  return request<Transaction>(`/transactions/${encodeURIComponent(transactionId)}`);
}

// notification-service

export function getNotifications(accountCode: string) {
  return request<Notification[]>(`/notifications?accountCode=${encodeURIComponent(accountCode)}`);
}
