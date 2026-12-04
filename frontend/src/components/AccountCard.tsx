import type { Account } from '../types';

function AccountCard({ account }: { account: Account }) {

  return(
    <div className ="account-card">
        <h2>Accounts</h2>
        <p><strong>{account.accountCode}</strong></p>
        <p>{account.balance.toFixed(2)}{account.currencyType}</p>

    </div>
  );
}

export default AccountCard;