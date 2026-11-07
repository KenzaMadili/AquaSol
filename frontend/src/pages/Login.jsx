
import { useState } from "react";
import { loginUser } from "../services/api";
import "./Login.css";

function Login() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();

    setError("");
    setSuccess("");
    setLoading(true);

    try {
      const data = await loginUser(email, password);

      if (!data?.token || !data?.role) {
        throw new Error("Réponse invalide du serveur.");
      }

      // Enregistrer les informations de connexion
      localStorage.setItem("token", data.token);
      localStorage.setItem("role", data.role);

      setSuccess(`Connexion réussie ! Rôle : ${data.role}`);

      console.log("Utilisateur connecté :", data.role);

      // La redirection sera ajoutée après la création
      // des pages correspondant aux rôles.

    } catch (err) {
      setError(err.message || "Une erreur est survenue.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="login-page">

      <section className="login-visual">
        <div className="brand">
          <span className="brand-icon">🌱</span>
          <h1>Aqua<span>Sol</span></h1>
        </div>

        <div className="visual-content">
          <p className="eyebrow">
            SMART AGRICULTURE PLATFORM
          </p>

          <h2>
            Grow smarter.<br />
            Farm better.
          </h2>

          <p className="visual-description">
            Manage your farm, optimize water usage
            and monitor solar energy in one place.
          </p>

          <div className="features">
            <div>🌿 <span>Manage your farm</span></div>
            <div>💧 <span>Optimize water usage</span></div>
            <div>☀️ <span>Track solar energy</span></div>
          </div>
        </div>

        <p className="visual-footer">
          Sustainable agriculture starts here.
        </p>
      </section>

      <section className="login-form-section">
        <div className="login-card">

          <div className="login-logo">☀️</div>

          <p className="welcome-label">WELCOME BACK</p>

          <h2>Sign in to AquaSol</h2>

          <p className="login-subtitle">
            Enter your credentials to access your account.
          </p>

          <form onSubmit={handleSubmit}>

            <div className="form-group">
              <label>Email address</label>

              <input
                type="email"
                placeholder="example@email.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
            </div>

            <div className="form-group">
              <label>Password</label>

              <div className="password-input">
                <input
                  type={showPassword ? "text" : "password"}
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                />

                <button
                  type="button"
                  className="show-password"
                  onClick={() => setShowPassword(!showPassword)}
                >
                  {showPassword ? "Hide" : "Show"}
                </button>
              </div>
            </div>

            {error && (
              <div className="login-error">
                {error}
              </div>
            )}

            {success && (
              <div className="login-success">
                {success}
              </div>
            )}

            <button
              type="submit"
              className="login-button"
              disabled={loading}
            >
              {loading ? "Signing in..." : "Sign in →"}
            </button>

          </form>

          <p className="login-help">
            Don't have an account?
            <span> Contact your administrator</span>
          </p>

        </div>
      </section>

    </div>
  );
}

export default Login;
