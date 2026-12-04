import { useState } from 'react';
import { createCustomer } from '../api';
import type { Customer } from '../types';

function CustomerSection() {
  const [name, setName] = useState('');
  const [surname, setSurname] = useState('');
  const [created, setCreated] = useState<Customer | null>(null);   // the result, once created
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: React.SubmitEvent<HTMLFormElement>) {
    e.preventDefault();                      // stop the browser from reloading the page
    setError(null);
    try {
      const customer = await createCustomer(name, surname);
      setCreated(customer);                  // → re-render shows the new customer
      setName('');
      setSurname('');
    } catch (err) {
      setError((err as Error).message);      // → re-render shows the error
    }
  }

  return (
    <section>
      <h2>Customers</h2>
      <form onSubmit={handleSubmit}>
        <input required placeholder="Name" value={name} onChange={e => setName(e.target.value)} />
        <input required placeholder="Surname" value={surname} onChange={e => setSurname(e.target.value)} />
        <button type="submit">Create customer</button>
      </form>

      {created && <p>Created {created.name} {created.surname}: <strong>{created.customerCode}</strong></p>}
      {error && <p className="error">{error}</p>}
    </section>
  );
}

export default CustomerSection;