import { useState } from "react";
import { Navigate, useNavigate, useSearchParams } from "react-router";
import { loginUser } from "../services/api";
import { homePath, isAuthenticated, saveSession } from "../services/auth";
import { Droplets, Sprout, Sun } from "lucide-react";
import BrandMark from "../components/BrandMark";
import LoginScene from "../components/LoginScene";
import "./Login.css";

function Login() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const sessionExpired = searchParams.get("expired") === "1";

  if (isAuthenticated()) {
    return <Navigate to={homePath()} replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();

    setError("");
    setLoading(true);

    try {
      // Read the actual form values so browser password managers/autofill work
      // even when they fill controlled inputs without dispatching React events.
      const formData = new FormData(e.currentTarget);
      const submittedEmail = String(formData.get("email") || "").trim();
      const submittedPassword = String(formData.get("password") || "");
      const data = await loginUser(submittedEmail, submittedPassword);

      if (!data?.token || !data?.role) {
        throw new Error("Invalid server response.");
      }

      saveSession(data.token, data.role);
      navigate(homePath(), { replace: true });
    } catch (err) {
      setError(err.message || "Something went wrong.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="login-page">

      <section className="login-visual">
        <div className="brand">
          <BrandMark size={44} className="login-brand-mark" />
          <h1>Aqua<span>Sol</span></h1>
        </div>

        <LoginScene />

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
            <div><Sprout size={16} /> <span>Manage your farm</span></div>
            <div><Droplets size={16} /> <span>Optimize water usage</span></div>
            <div><Sun size={16} /> <span>Track solar energy</span></div>
          </div>
        </div>

        <p className="visual-footer">
          Sustainable agriculture starts here.
        </p>
      </section>

      <section className="login-form-section">
        <div className="login-card">

          <div className="login-logo"><BrandMark size={48} /></div>

          <p className="welcome-label">WELCOME BACK</p>

          <h2>Sign in to AquaSol</h2>

          <p className="login-subtitle">
            Enter your credentials to access your account.
          </p>

          <form onSubmit={handleSubmit}>

            <div className="form-group">
              <label htmlFor="email">Email address</label>

              <input
                id="email"
                name="email"
                type="email"
                autoComplete="username"
                placeholder="example@email.com"
                value={email}
                onChange={(e) => { setEmail(e.target.value); setError(""); }}
                required
              />
            </div>

            <div className="form-group">
              <label htmlFor="password">Password</label>


              <div className="password-input">
                <input
                  id="password"
                  name="password"
                  type={showPassword ? "text" : "password"}
                  autoComplete="current-password"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => { setPassword(e.target.value); setError(""); }}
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
              <div className="login-error" role="alert">
                {error}
              </div>
            )}

            {sessionExpired && !error && (
              <div className="login-error login-notice">
                Your session has expired. Please sign in again.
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
