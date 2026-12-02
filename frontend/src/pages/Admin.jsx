import { useEffect, useState } from "react";
import { createUser, getServicesHealth, listUsers, setUserActive, setUserRole } from "../services/adminApi";
import { formatDateTime } from "../utils/format";
import "./Admin.css";

const emptyForm = { email: "", password: "", firstName: "", lastName: "", role: "AGRICULTEUR" };
const roleLabels = { AGRICULTEUR: "Farmer", ADMIN: "Administrator" };

// Écran de l'administrateur : comptes et état technique de la plateforme.
// Aucune donnée agricole ici (moindre privilège) : le backend la refuse de toute façon au rôle ADMIN.
function Admin() {
  const [users, setUsers] = useState(null);
  const [usersError, setUsersError] = useState("");
  const [health, setHealth] = useState({ items: null, error: "" });
  const [form, setForm] = useState(emptyForm);
  const [formError, setFormError] = useState("");
  const [saving, setSaving] = useState(false);
  const [busyId, setBusyId] = useState(null);
  const [actionError, setActionError] = useState("");
  const [refreshKey, setRefreshKey] = useState(0);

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
    } catch (error) {
      setFormError(error.status === 409 ? "An account already exists with this email." : error.message);
    } finally {
      setSaving(false);
    }
  }

  async function runAction(user, action) {
    setBusyId(user.id);
    setActionError("");
    try {
      const updated = await action();
      setUsers((current) => current.map((item) => (item.id === user.id ? updated : item)));
    } catch (error) {
      setActionError(error.message);
    } finally {
      setBusyId(null);
    }
  }

  return (
    <main className="page-content admin-page">
      <div className="admin-heading">
        <div><p className="page-eyebrow">Administration</p><h1>Users and platform</h1></div>
        <button type="button" className="secondary-button" onClick={() => setRefreshKey((key) => key + 1)}>Refresh</button>
      </div>

      <section className="admin-section" aria-labelledby="create-title">
        <h2 id="create-title">Create an account</h2>
        <form className="admin-form" onSubmit={handleCreate}>
          <label>First name<input name="firstName" value={form.firstName} onChange={updateField} required /></label>
          <label>Last name<input name="lastName" value={form.lastName} onChange={updateField} required /></label>
          <label>Email<input name="email" type="email" value={form.email} onChange={updateField} required /></label>
          <label>Temporary password<input name="password" type="password" value={form.password} onChange={updateField} required autoComplete="new-password" /></label>
          <label>Role
            <select name="role" value={form.role} onChange={updateField}>
              <option value="AGRICULTEUR">Farmer</option>
              <option value="ADMIN">Administrator</option>
            </select>
          </label>
          <button type="submit" className="primary-button" disabled={saving}>{saving ? "Creating..." : "Create account"}</button>
        </form>
        {formError && <p className="page-error" role="alert">{formError}</p>}
      </section>

      <section className="admin-section" aria-labelledby="users-title">
        <h2 id="users-title">Accounts</h2>
        {usersError && <p className="page-error" role="alert">{usersError}</p>}
        {actionError && <p className="page-error" role="alert">{actionError}</p>}
        {users === null && !usersError && <p className="page-status">Loading users...</p>}
        {users && (
          <div className="admin-table-wrapper">
            <table className="admin-table">
              <thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th>Actions</th></tr></thead>
              <tbody>
                {users.map((user) => (
                  <tr key={user.id}>
                    <td>{user.firstName} {user.lastName}</td>
                    <td>{user.email}</td>
                    <td>
                      <select aria-label={`Role of ${user.email}`} value={user.role} disabled={busyId === user.id}
                        onChange={(event) => runAction(user, () => setUserRole(user.id, event.target.value))}>
                        {Object.entries(roleLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                      </select>
                    </td>
                    <td><span className={`admin-badge ${user.active ? "admin-active" : "admin-inactive"}`}>{user.active ? "Active" : "Disabled"}</span></td>
                    <td>
                      <button type="button" className="secondary-button" disabled={busyId === user.id}
                        onClick={() => runAction(user, () => setUserActive(user.id, !user.active))}>
                        {user.active ? "Disable" : "Enable"}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="admin-section" aria-labelledby="health-title">
        <h2 id="health-title">Services</h2>
        {health.error && <p className="page-error" role="alert">{health.error}</p>}
        {health.items === null && !health.error && <p className="page-status">Checking services...</p>}
        {health.items && (
          <ul className="admin-health">
            {health.items.map((item) => (
              <li key={item.service} className={item.status === "UP" ? "admin-up" : "admin-down"}>
                <strong>{item.service}</strong>
                <span>{item.status}</span>
                {item.checkedAt && <small>{formatDateTime(item.checkedAt)}</small>}
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  );
}

export default Admin;
