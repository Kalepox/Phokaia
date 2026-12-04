export type Customer = { customerCode: string;
                         name: string;
                         surname: string };

export type Account = {
  accountCode: string;
  customerCode: string;
  currencyType: string;
  balance: number;
};