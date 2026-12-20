import { useState } from "react";
import toast from "../utils/toast";
import { LogOut } from "lucide-react";
import client from "../api/client";
import { errorMessage, fieldErrors } from "../api/errors";
import { PasswordInput } from "../components/AuthShell";
import ErrorState from "../components/ErrorState";
import { Button, Card, Field, PageHeader, Skeleton } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { initials } from "../utils/format";
import { useLoad } from "../utils/useLoad";

const fetchProfile = async () => (await client.get("/me")).data;

function NameForm({ current }) {
  const { updateName } = useAuth();
  const [fullName, setFullName] = useState(current);
  const [saving, setSaving] = useState(false);

  const save = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      const { data } = await client.put("/me", { fullName });
      updateName(data.fullName);
      toast.success("Name saved");
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Card>
      <form onSubmit={save} className="space-y-4">
        <Field label="Full name">
          <input className="input" required maxLength={100} autoComplete="name" value={fullName} onChange={(e) => setFullName(e.target.value)} />
        </Field>
        <Button type="submit" className="w-full" disabled={saving || fullName.trim() === ""}>Save name</Button>
      </form>
    </Card>
  );
}

function PasswordForm() {
  const { startSession } = useAuth();
  const [form, setForm] = useState({ currentPassword: "", newPassword: "" });
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  const save = async (e) => {
    e.preventDefault();
    setError("");
    setSaving(true);
    try {
      // The server signs out every device and returns a new session for this one
      const { data } = await client.post("/me/change-password", form);
      startSession(data);
      setForm({ currentPassword: "", newPassword: "" });
      toast.success("Password changed. Other devices are signed out.");
    } catch (err) {
      setError(fieldErrors(err).newPassword ?? errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Card>
      <h2 className="mb-4 font-semibold">Change password</h2>
      <form onSubmit={save} className="space-y-4">
        <Field label="Current password">
          <PasswordInput required autoComplete="current-password" value={form.currentPassword}
            onChange={(e) => setForm({ ...form, currentPassword: e.target.value })} />
        </Field>
        <Field label="New password">
          <PasswordInput required autoComplete="new-password" value={form.newPassword}
            onChange={(e) => setForm({ ...form, newPassword: e.target.value })} />
        </Field>
        {error && <p role="alert" className="text-sm font-medium text-neg">{error}</p>}
        <Button type="submit" className="w-full" disabled={saving}>Change password</Button>
      </form>
    </Card>
  );
}

export default function Profile() {
  const { user, logout } = useAuth();
  const { data: profile, error, reload } = useLoad(fetchProfile);

  return (
    <div className="max-w-2xl">
      <PageHeader title="Profile" back="/more" />
      {error ? <ErrorState message={error} onRetry={reload} /> : !profile ? <Skeleton heights={[110, 170, 260]} /> : (
        <div className="space-y-4">
          <Card className="flex items-center gap-4">
            <span className="grid size-14 shrink-0 place-items-center rounded-full bg-hero text-lg font-semibold text-white">{initials(user?.fullName)}</span>
            <div className="min-w-0">
              <p className="truncate text-lg font-semibold">{user?.fullName}</p>
              <p className="truncate text-sm text-muted">{profile.email}</p>
              <p className="text-sm text-muted">{profile.transactionCount} transactions since {profile.memberSince}</p>
            </div>
          </Card>
          <NameForm current={profile.fullName} />
          <PasswordForm />
          <Button variant="danger" className="w-full" onClick={logout}><LogOut size={18} /> Log out</Button>
        </div>
      )}
    </div>
  );
}
