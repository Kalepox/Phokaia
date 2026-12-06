function Header() {
  return (
    <header className="header">
      <div className="header-inner">
        <div className="brand">
          <span className="logo" aria-hidden="true">Φ</span>
          <div>
            <h1>Bank of Phokaia</h1>
            <p>Spring Boot microservices · Apache Kafka · API Gateway</p>
          </div>
        </div>
        <span className="gateway-chip">via gateway :8080/api</span>
      </div>
    </header>
  );
}

export default Header;
