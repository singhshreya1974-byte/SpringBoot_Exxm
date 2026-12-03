import { NavLink } from 'react-router-dom';
import { USE_MOCK } from '../services/api';

const LINKS = [
  { to: '/', label: 'Dashboard' },
  { to: '/contacts', label: 'Contacts' },
  { to: '/ledger', label: 'Ledger' },
  { to: '/audit', label: 'Audit history' },
];

export default function Navbar() {
  return (
    <header className="navbar">
      <div className="navbar-inner">
        <div className="brand">
          <span className="brand-mark">₹</span>
          <div>
            <strong>Munim AI</strong>
            <small>Voice-note khata</small>
          </div>
        </div>

        <nav className="nav-links">
          {LINKS.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.to === '/'}
              className={({ isActive }) => (isActive ? 'nav-link active' : 'nav-link')}
            >
              {link.label}
            </NavLink>
          ))}
        </nav>

        {USE_MOCK && <span className="badge badge-warn">Mock data</span>}
      </div>
    </header>
  );
}