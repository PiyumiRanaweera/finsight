import { useState } from "react";
import { Link } from "react-router-dom";
import { errorMessage } from "../api/errors";
import AuthShell, { PasswordInput } from "../components/AuthShell";
import { Button, Field } from "../components/ui";
import { useAuth } from "../context/AuthContext";

export default function Login() {
  const { login } = useAuth();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setError("");
    setLoading(true);
    try {
      await login(email, password); // signing in leaves this page by itself
    } catch (err) {
      setError(errorMessage(err));
      setLoading(false);
    }
  };

  return (
    <AuthShell title="Welcome back" subtitle="Sign in to FinSight">
      <form onSubmit={submit} className="space-y-5">
        <Field label="Email">
          <input className="input" type="email" required autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </Field>
        <Field label="Password">
          <PasswordInput required autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </Field>
        {error && <p role="alert" className="text-sm font-medium text-neg">{error}</p>}
        <Button type="submit" className="w-full" disabled={loading}>{loading ? "Signing in…" : "Sign in"}</Button>
      </form>
      <p className="mt-6 text-center text-[15px] text-muted">
        New here? <Link to="/register" className="font-semibold text-accent-ink">Create an account</Link>
      </p>
    </AuthShell>
  );
}
