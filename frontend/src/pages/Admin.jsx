import { useEffect, useState } from "react";
import { createUser, getServicesHealth, listUsers, setUserActive, setUserRole } from "../services/adminApi";
import { getEmail } from "../services/auth";
import { SkeletonCards } from "../components/ui/Skeleton";
import "./Admin.css";

const emptyForm = { email: "", password: "", firstName: "", lastName: "", role: "AGRICULTEUR" };
const roleLabels = { AGRICULTEUR: "Farmer", ADMIN: "Administrator" };

function initials(user) {
  return `${user.firstName?.[0] ?? ""}${user.lastName?.[0] ?? ""}`.toUpperCase() || "?";
}

// Écran de l'administrateur : comptes et état technique de la plateforme.
// Aucune donnée agricole ici (moindre privilège) : le backend la refuse de toute façon au rôle ADMIN.
function Admin() {
  const [users, setUsers] = useState(null);
  const [usersError, setUsersError] = useState("");
  const [health, setHealth] = useState({ items: null, error: "" });
  const [form, setForm] = useState(emptyForm);
  const [showForm, setShowForm] = useState(false);
  const [formError, setFormError] = useState("");
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState(null);
  const [actionError, setActionError] = useState("");
  const [notice, setNotice] = useState("");
  const [search, setSearch] = useState("");
  const [refreshKey, setRefreshKey] = useState(0);
  const myEmail = getEmail()?.toLowerCase();

  useEffect(() => {
    let ignore = false;
    listUsers()
      .then((items) => { if (!ignore) { setUsers(items); setUsersError(""); } })
      .catch((error) => { if (!ignore) setUsersError(error.message); });
    getServicesHealth()
      .then((items) => { if (!ignore) setHealth({ items, error: "" }); })
      .catch((error) => { if (!ignore) setHealth({ items: null, error: error.message }); });
    return () => { ignore = true; };
  }, [refreshKey]);

  function updateField(event) {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  }

  async function handleCreate(event) {
    event.preventDefault();
    if (form.password.length < 8) {
      setFormError("The password must contain at least 8 characters.");
      return;
    }
    setSaving(true);
    setFormError("");
    try {
      const created = await createUser(form);
      setUsers((current) => [...(current ?? []), created]);
      setForm(emptyForm);
      setShowForm(false);
      setNotice(`Account created for ${created.email}.`);
    } catch (error) {
      setFormError(error.status === 409 ? "An account already exists with this email." : error.message);
    } finally {
      setSaving(false);
    }
  }

  async function runAction(user, action) {
    setBusyId(user.id);
    setActionError("");
    setNotice("");
    try {
      const updated = await action();
      setUsers((current) => current.map((item) => (item.id === user.id ? updated : item)));
    } catch (error) {
      setActionError(error.message);
    } finally {
      setBusyId(null);
    }
  }

  const activeCount = users?.filter((user) => user.active).length ?? 0;
  const upCount = health.items?.filter((item) => item.status === "UP").length ?? 0;
  const query = search.trim().toLowerCase();
  const visibleUsers = (users ?? []).filter((user) =>
    !query || `${user.firstName} ${user.lastName} ${user.email}`.toLowerCase().includes(query));

  return (
    <main className="page-content admin-page">
      <section className="page-hero" aria-label="Administration overview">
        <div>
          <h1>Administration</h1>
          <p className="page-hero-chips admin-chips">
            {users && <span>{users.length} accounts</span>}
            {users && <span>{activeCount} active</span>}
            {health.items && (
              <span className={upCount < health.items.length ? "is-warning" : ""}>
                {upCount}/{health.items.length} services up
              </span>
            )}
          </p>
        </div>
        <div className="page-hero-actions admin-hero-actions">
          <button type="button" className="ui-button ui-button--glass admin-ghost-button" onClick={() => { setShowForm((value) => !value); setFormError(""); }}>
            {showForm ? "Close form" : "+ New account"}
          </button>
          <button type="button" className="page-hero-button" onClick={() => setRefreshKey((key) => key + 1)}>Refresh</button>
        </div>
      </section>

      {notice && <p className="page-success" role="status">{notice}</p>}

      {showForm && (
        <section className="admin-card" aria-labelledby="create-title">
          <h2 id="create-title">New account</h2>
          <form className="admin-form ui-fields" onSubmit={handleCreate}>
            <label>First name<input name="firstName" value={form.firstName} onChange={updateField} required /></label>
            <label>Last name<input name="lastName" value={form.lastName} onChange={updateField} required /></label>
            <label>Email<input name="email" type="email" value={form.email} onChange={updateField} required /></label>
            <label>Temporary password<input name="password" type="password" value={form.password} onChange={updateField} required autoComplete="new-password" placeholder="At least 8 characters" /></label>
            <label>Role
              <select name="role" value={form.role} onChange={updateField}>
                <option value="AGRICULTEUR">Farmer</option>
                <option value="ADMIN">Administrator</option>
              </select>
            </label>
            <button type="submit" className="primary-button admin-primary-button" disabled={saving}>{saving ? "Creating…" : "Create account"}</button>
          </form>
          {formError && <p className="page-error" role="alert">{formError}</p>}
        </section>
      )}

      <section className="admin-card admin-services" aria-labelledby="health-title">
        <h2 id="health-title">Services</h2>
        {health.error && <p className="page-error" role="alert">{health.error}</p>}
        {health.items === null && !health.error && <p className="page-status">Checking services…</p>}
        {health.items && (
          <ul className="admin-health" aria-label="Services">
            {health.items.map((item) => (
              <li key={item.service} className={item.status === "UP" ? "is-up" : "is-down"}>
                <span className="admin-dot" aria-hidden="true" />
                <strong>{item.service}</strong>
                <span className="admin-health-status">{item.status}</span>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="admin-card" aria-labelledby="users-title">
        <div className="admin-card-head">
          <h2 id="users-title">Accounts</h2>
          <input className="admin-search" type="search" aria-label="Search accounts" placeholder="Search name or email"
            value={search} onChange={(event) => setSearch(event.target.value)} />
        </div>
        {usersError && <p className="page-error" role="alert">{usersError}</p>}
        {actionError && <p className="page-error" role="alert">{actionError}</p>}
        {users === null && !usersError && <SkeletonCards label="Loading accounts…" variant="rows" count={4} />}
        {users && (
          <div className="admin-table-wrapper ui-table-wrap">
            <table className="admin-table ui-table">
              <thead><tr><th>Account</th><th>Role</th><th>Status</th><th><span className="visually-hidden">Actions</span></th></tr></thead>
              <tbody>
                {visibleUsers.map((user) => {
                  const isMe = user.email?.toLowerCase() === myEmail;
                  return (
                    <tr key={user.id} className={user.active ? "" : "is-disabled"}>
                      <td>
                        <div className="admin-account">
                          <span className="admin-avatar" aria-hidden="true">{initials(user)}</span>
                          <div>
                            <strong>{user.firstName} {user.lastName}{isMe && <span className="admin-you">You</span>}</strong>
                            <span>{user.email}</span>
                          </div>
                        </div>
                      </td>
                      <td>
                        <select aria-label={`Role of ${user.email}`} value={user.role} disabled={busyId === user.id || isMe}
                          onChange={(event) => runAction(user, () => setUserRole(user.id, event.target.value))}>
                          {Object.entries(roleLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                        </select>
                      </td>
                      <td><span className={`admin-badge ${user.active ? "admin-active" : "admin-inactive"}`}>{user.active ? "Active" : "Disabled"}</span></td>
                      <td className="admin-actions">
                        {!isMe && (
                          <button type="button" className="admin-small-button" disabled={busyId === user.id}
                            onClick={() => runAction(user, () => setUserActive(user.id, !user.active))}>
                            {user.active ? "Disable" : "Enable"}
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
            {visibleUsers.length === 0 && <p className="admin-muted">No account matches “{search}”.</p>}
          </div>
        )}
      </section>
    </main>
  );
}

export default Admin;
