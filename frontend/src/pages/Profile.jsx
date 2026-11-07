import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { getMyProfile } from "../services/api";
import { clearSession } from "../services/auth";
import ProfileForm from "../components/ProfileForm";
import PasswordForm from "../components/PasswordForm";
import "./Profile.css";

const ROLE_LABELS = {
  ADMIN: "Administrator",
  AGRICULTEUR: "Farmer",
};

function formatDate(value) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "—";
  return date.toLocaleDateString("en-GB", {
    day: "numeric",
    month: "long",
    year: "numeric",
  });
}

function getInitials(profile) {
  return `${profile.firstName?.[0] ?? ""}${profile.lastName?.[0] ?? ""}`.toUpperCase();
}

function Profile() {
  const navigate = useNavigate();
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let ignore = false;

    getMyProfile()
      .then((data) => {
        if (!ignore) setProfile(data);
      })
      .catch((err) => {
        if (!ignore) setError(err.message || "Unable to load your profile.");
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });

    return () => {
      ignore = true;
    };
  }, []);

  const handleLogout = () => {
    clearSession();
    navigate("/login", { replace: true });
  };

  return (
    <div className="profile-page">
      <header className="profile-header">
        <div className="profile-brand">
          <span aria-hidden="true">🌱</span> Aqua<span className="brand-accent">Sol</span>
        </div>
        <button type="button" className="logout-button" onClick={handleLogout}>
          Log out
        </button>
      </header>

      <main className="profile-content">
        <p className="profile-eyebrow">ACCOUNT</p>
        <h1>My profile</h1>

        {loading && (
          <p className="profile-status" role="status">
            Loading your profile...
          </p>
        )}

        {error && (
          <div className="profile-error" role="alert">
            {error}
          </div>
        )}

        {profile && (
          <>
            <section className="profile-card" aria-labelledby="profile-name">
              <div className="profile-identity">
                <div className="profile-avatar" aria-hidden="true">
                  {getInitials(profile)}
                </div>
                <div>
                  <h2 id="profile-name">
                    {profile.firstName} {profile.lastName}
                  </h2>
                  <p className="profile-email">{profile.email}</p>
                </div>
              </div>

              <dl className="profile-details">
                <div>
                  <dt>Role</dt>
                  <dd>
                    <span className="role-badge">
                      {ROLE_LABELS[profile.role] ?? profile.role}
                    </span>
                  </dd>
                </div>
                <div>
                  <dt>Account status</dt>
                  <dd>{profile.active ? "Active" : "Inactive"}</dd>
                </div>
                <div>
                  <dt>Member since</dt>
                  <dd>{formatDate(profile.createdAt)}</dd>
                </div>
              </dl>
            </section>

            <section className="profile-card profile-section">
              <ProfileForm profile={profile} onUpdated={setProfile} />
            </section>

            <section className="profile-card profile-section">
              <PasswordForm />
            </section>
          </>
        )}
      </main>
    </div>
  );
}

export default Profile;