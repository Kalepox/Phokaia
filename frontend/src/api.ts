import type { Account, Customer } from './types';

// Calls the backend; if it answers with an error, throws it with the ProblemDetail's message
async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const response = await fetch(`/api${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  if (!response.ok) {
    const problem = await response.json().catch(() => null);
    throw new Error(problem?.detail ?? `Request failed (${response.status})`);
  }
  return response.json();
}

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
  return request<Account>(`/accounts/${accountCode}/deposit`, { method: 'POST', body: JSON.stringify({ amount }) });
}