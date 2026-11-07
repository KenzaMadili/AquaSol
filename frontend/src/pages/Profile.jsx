import { useNavigate } from "react-router";
import { clearSession } from "../services/auth";

function Profile() {
  const navigate = useNavigate();

  const handleLogout = () => {
    clearSession();
    navigate("/login", { replace: true });
  };

  return (
    <main style={{ padding: "2rem" }}>
      <h1>My profile</h1>
      <p>Profile page coming soon.</p>
      <button type="button" onClick={handleLogout}>Log out</button>
    </main>
  );
}

export default Profile;