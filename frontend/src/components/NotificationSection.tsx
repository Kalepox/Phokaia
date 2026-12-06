import { useState } from 'react';
import { getNotifications } from '../api';
import type { Notification, NotificationType } from '../types';

const LABELS: Record<NotificationType, string> = {
  TRANSFER_SENT: 'Sent',
  TRANSFER_RECEIVED: 'Received',
  TRANSFER_FAILED: 'Failed',
};

function NotificationSection() {
  const [accountCode, setAccountCode] = useState('');
  const [notifications, setNotifications] = useState<Notification[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: React.SubmitEvent<HTMLFormElement>) {
    e.preventDefault();
    setError(null);
    try {
      setNotifications(await getNotifications(accountCode));
    } catch (err) {
      setError((err as Error).message);
    }
  }

  return (
    <section className="card">
      <h2>Notifications</h2>
      <p className="hint">Created by notification-service from the Kafka result events.</p>

      <form onSubmit={handleSubmit}>
        <input required placeholder="Account code" value={accountCode} onChange={e => setAccountCode(e.target.value)} />
        <button type="submit">Show notifications</button>
      </form>

      {error && <p className="error">{error}</p>}

      {notifications && notifications.length === 0 && <p className="hint">No notifications for this account yet.</p>}

      {notifications && notifications.length > 0 && (
        <ul className="notifications">
          {notifications.map(n => (
            <li key={n.id} className={`notification ${n.type.toLowerCase()}`}>
              <span className="tag">{LABELS[n.type]}</span>
              <span className="message">{n.message}</span>
              <time className="time">{new Date(n.createdAt).toLocaleString()}</time>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

export default NotificationSection;
