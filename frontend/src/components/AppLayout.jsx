import { NavLink, Outlet, useNavigate } from "react-router";
import { clearSession, getRole } from "../services/auth";
import "./AppLayout.css";

function AppLayout() {
  const navigate = useNavigate();
  const isFarmer = getRole() === "AGRICULTEUR";
  // Le solar-service n'accepte que ces deux rôles : inutile d'afficher le lien aux autres.
  const canSeeSolar = isFarmer || getRole() === "ADMIN";

  const handleLogout = () => {
    clearSession();
    navigate("/login", { replace: true });
  };

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-brand">
          <span aria-hidden="true">🌱</span> Aqua<span className="brand-accent">Sol</span>
        </div>

        <nav className="app-nav" aria-label="Main navigation">
          {isFarmer && <NavLink to="/farms">My farms</NavLink>}
          {canSeeSolar && <NavLink to="/solar">Solar</NavLink>}
          <NavLink to="/water">Water</NavLink>
          <NavLink to="/profile">My profile</NavLink>
        </nav>

        <button type="button" className="logout-button" onClick={handleLogout}>
          Log out
        </button>
      </header>

      <Outlet />
    </div>
  );
}

export default AppLayout;