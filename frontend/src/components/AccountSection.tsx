import { useState } from 'react';
import { getAccounts, openAccount, deposit } from '../api';
import type { Account } from '../types';
import AccountCard from './AccountCard';      // same folder → ./

function AccountSection() {
  // Form inputs
  const [customerCode, setCustomerCode] = useState('');
  const [currencyType, setCurrencyType] = useState('TRY');
  const [accountCode, setAccountCode] = useState('');
  const [amount, setAmount] = useState('');

  // Data shown on screen
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [error, setError] = useState<string | null>(null);

  // Shared helper: (re)load the accounts of a customer
  async function loadAccounts(code: string) {
    const list = await getAccounts(code);
    setAccounts(list);
  }

  // Runs an action and shows its error message if it fails (one place instead of three try/catch blocks)
  async function run(action: () => Promise<void>) {
    setError(null);
    try {
      await action();
    } catch (err) {
      setError((err as Error).message);
    }
  }

  function handleShow(e: React.SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    run(() => loadAccounts(customerCode));
  }

  function handleOpen(e: React.SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    
    if (!customerCode.trim()) {
      setError('Enter a customer code above first');
      return;
    }
    run(async () => {
      await openAccount(customerCode, currencyType);
      await loadAccounts(customerCode);
    });
  }

  function handleDeposit(e: React.SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    run(async () => {
      const updated = await deposit(accountCode, Number(amount));
      setAmount('');
      await loadAccounts(updated.customerCode);
    });
  }

  return (
    <section className="card">
      <h2>Accounts</h2>
      <p className="hint">account-service · one account per currency per customer</p>

      {/* 1. Show a customer's accounts, and open a new one for them */}
      <form onSubmit={handleShow}>
        <input required placeholder="Customer code" value={customerCode} onChange={e => setCustomerCode(e.target.value)} />
        <button type="submit">Show accounts</button>
      </form>

      <form onSubmit={handleOpen}>
        <select value={currencyType} onChange={e => setCurrencyType(e.target.value)}>
          <option value="TRY">TRY</option>
          <option value="USD">USD</option>
          <option value="EUR">EUR</option>
        </select>
        <button type="submit" className="secondary">Open account for this customer</button>
      </form>

      {/* 2. Deposit into any account */}
      <form onSubmit={handleDeposit}>
        <input required placeholder="Account code" value={accountCode} onChange={e => setAccountCode(e.target.value)} />
        <input required placeholder="Amount" type="number" min="0.01" step="0.01" value={amount} onChange={e => setAmount(e.target.value)} />
        <button type="submit">Deposit</button>
      </form>

      {error && <p className="error">{error}</p>}

      {/* 3. The list: one AccountCard per account */}
      {accounts.length > 0 && (
        <div className="account-list">
          {accounts.map(account => (
            <AccountCard key={account.accountCode} account={account} />
          ))}
        </div>
      )}
    </section>
  );
}

export default AccountSection;
