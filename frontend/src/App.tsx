import Header from './components/Header';
import AccountSection from './components/AccountSection';
import CustomerSection from './components/CustomerSection';
import TransferSection from './components/TransferSection';
import NotificationSection from './components/NotificationSection';

function App() {
  return (
    <>
      <Header />
      <main className="grid">
        <CustomerSection />
        <AccountSection />
        <TransferSection />
        <NotificationSection />
      </main>
    </>
  );
}

export default App;
