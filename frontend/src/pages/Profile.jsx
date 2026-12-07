import { useEffect, useState } from "react";
import { getMyProfile } from "../services/api";
import ProfileForm from "../components/ProfileForm";
import PasswordForm from "../components/PasswordForm";
import { SkeletonCards } from "../components/ui/Skeleton";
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
    month: "short",
    year: "numeric",
  });
}

function getInitials(profile) {
  return `${profile.firstName?.[0] ?? ""}${profile.lastName?.[0] ?? ""}`.toUpperCase();
}

function Profile() {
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

  return (
    <main className="page-content profile-page">
      <section className="page-hero profile-hero" aria-label="Profile overview">
        {profile ? (
          <div className="profile-identity">
            <div className="profile-avatar" aria-hidden="true">{getInitials(profile)}</div>
            <div>
              <h1 id="profile-name">{profile.firstName} {profile.lastName}</h1>
              <p className="page-hero-chips profile-chips">
                <span>{profile.email}</span>
                <span>{ROLE_LABELS[profile.role] ?? profile.role}</span>
                <span>Since {formatDate(profile.createdAt)}</span>
              </p>
            </div>
          </div>
        ) : (
          <h1>My profile</h1>
        )}
      </section>

      {loading && <SkeletonCards label="Loading your profile..." role="status" count={2} />}
      {error && <div className="profile-error" role="alert">{error}</div>}

      {profile && (
        <div className="profile-grid">
          <section className="profile-card"><ProfileForm profile={profile} onUpdated={setProfile} /></section>
          <section className="profile-card"><PasswordForm /></section>
        </div>
      )}
    </main>
  );
}

export default Profile;