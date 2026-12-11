const STACK = ['Spring Boot', 'Apache Kafka', 'PostgreSQL', 'API Gateway', 'React'];

const FLOW = ['Transfer request', 'API Gateway', 'transaction-service', 'Kafka', 'account-service', 'Result + notifications'];

function Header() {
  return (
    <header className="header">
      <div className="header-inner">
        <div className="brand">
          <span className="logo" aria-hidden="true">Φ</span>
          <div>
            <h1>Bank of Phokaia</h1>
            <p>Event-driven microservice banking platform</p>
          </div>
        </div>
        <ul className="stack">
          {STACK.map(item => <li key={item}>{item}</li>)}
        </ul>
      </div>

      {/* How one transfer travels through the system */}
      <div className="flow-strip">
        <ol className="flow">
          {FLOW.map(step => <li key={step}>{step}</li>)}
        </ol>
      </div>
    </header>
  );
}

export default Header;
