import { useEffect, useState } from 'react';
import { getTransaction, requestTransfer } from '../api';
import type { Transaction } from '../types';

function TransferSection() {
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [amount, setAmount] = useState('');
  const [transaction, setTransaction] = useState<Transaction | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: React.SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    setError(null);
    try {
      const created = await requestTransfer(from, to, Number(amount));
      setTransaction(created);           // status: PENDING → starts the polling below
      setAmount('');
    } catch (err) {
      setError((err as Error).message);
    }
  }

  // Poll while the transfer is PENDING; stop as soon as it's COMPLETED or FAILED
  useEffect(() => {
    if (!transaction || transaction.status !== 'PENDING') {
      return;                             // nothing to wait for
    }
    const interval = setInterval(async () => {
      try {
        const latest = await getTransaction(transaction.transactionId);
        setTransaction(latest);           // new status → re-render → this effect re-runs
      } catch (err) {
        setError((err as Error).message);
      }
    }, 1000);

    return () => clearInterval(interval); // cleanup: stop the old interval
  }, [transaction]);

  return (
    <section className="card">
      <h2>Transfers</h2>
      <p className="hint">transaction-service answers 202 PENDING; the result arrives through Kafka</p>

      <form onSubmit={handleSubmit}>
        <input required placeholder="From account" value={from} onChange={e => setFrom(e.target.value)} />
        <input required placeholder="To account" value={to} onChange={e => setTo(e.target.value)} />
        <input required placeholder="Amount" type="number" min="0.01" step="0.01"
               value={amount} onChange={e => setAmount(e.target.value)} />
        <button type="submit">Send</button>
      </form>

      {error && <p className="error">{error}</p>}

      {transaction && (
        <div className="transfer-status">
          <div className="transfer-line">
            <span className="amount">{transaction.amount.toFixed(2)}</span>
            <span className="code">{transaction.fromAccountCode}</span>
            <span className="arrow" aria-hidden="true">→</span>
            <span className="code">{transaction.toAccountCode}</span>
          </div>
          <span className={`badge status-${transaction.status.toLowerCase()}`}>{transaction.status}</span>
          {transaction.failureReason && <p className="error">{transaction.failureReason}</p>}
          <p className="hint mono">id {transaction.transactionId}</p>
        </div>
      )}
    </section>
  );
}

export default TransferSection;
