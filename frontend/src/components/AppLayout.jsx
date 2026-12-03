import { NavLink, Outlet, useNavigate } from "react-router";
import { clearSession, getRole } from "../services/auth";
import "./AppLayout.css";

function AppLayout() {
  const navigate = useNavigate();
  const isFarmer = getRole() === "AGRICULTEUR";
  const isAdmin = getRole() === "ADMIN";

  const handleLogout = () => {
    clearSession();
    navigate("/login", { replace: true });
  };

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-brand"><span aria-hidden="true">🌱</span> Aqua<span className="brand-accent">Sol</span></div>
        <nav className="app-nav" aria-label="Main navigation">
          {isFarmer && <NavLink to="/dashboard">Dashboard</NavLink>}
          {isFarmer && <NavLink to="/farms">My farms</NavLink>}
          {isFarmer && <NavLink to="/water">Water</NavLink>}
          {isFarmer && <NavLink to="/soil">Soil</NavLink>}
          {isFarmer && <NavLink to="/irrigation">Irrigation</NavLink>}
          {isFarmer && <NavLink to="/alerts">Alerts</NavLink>}
          {isFarmer && <NavLink to="/solar">Solar</NavLink>}
          {isFarmer && <NavLink to="/weather">Weather</NavLink>}
          {isAdmin && <NavLink to="/admin">Administration</NavLink>}
          <NavLink to="/profile">My profile</NavLink>
        </nav>
        <button type="button" className="logout-button" onClick={handleLogout}>Log out</button>
      </header>
      <Outlet />
    </div>
  );
}

export default AppLayout;
