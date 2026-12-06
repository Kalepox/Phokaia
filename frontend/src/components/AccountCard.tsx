import type { Account } from '../types';

function AccountCard({ account }: { account: Account }) {
  return (
    <div className="account-card">
      <span className="code">{account.accountCode}</span>
      <span className="balance">
        {account.balance.toFixed(2)} <span className="currency">{account.currencyType}</span>
      </span>
    </div>
  );
}

export default AccountCard;
