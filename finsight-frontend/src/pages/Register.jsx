import { useState } from "react";
import { Link } from "react-router-dom";
import { errorMessage, fieldErrors } from "../api/errors";
import AuthShell, { PasswordInput } from "../components/AuthShell";
import { Button, Field } from "../components/ui";
import { useAuth } from "../context/AuthContext";

export default function Register() {
  const { register } = useAuth();
  const [form, setForm] = useState({ fullName: "", email: "", password: "" });
  const [errors, setErrors] = useState({});
  const [loading, setLoading] = useState(false);

  const bind = (field) => ({
    value: form[field],
    onChange: (e) => {
      setForm({ ...form, [field]: e.target.value });
      setErrors({ ...errors, [field]: undefined, form: undefined });
    },
  });

  const submit = async (e) => {
    e.preventDefault();
    setErrors({});
    setLoading(true);
    try {
      await register(form.email, form.password, form.fullName);
    } catch (err) {
      const fields = fieldErrors(err);
      setErrors(Object.keys(fields).length > 0 ? fields : { form: errorMessage(err) });
      setLoading(false);
    }
  };

  return (
    <AuthShell title="Create your account" subtitle="Track spending, budgets and savings in one place">
      <form onSubmit={submit} className="space-y-5" noValidate>
        <Field label="Full name" error={errors.fullName}>
          <input className="input" autoComplete="name" {...bind("fullName")} />
        </Field>
        <Field label="Email" error={errors.email}>
          <input className="input" type="email" autoComplete="email" {...bind("email")} />
        </Field>
        <Field label="Password (at least 8 characters)" error={errors.password}>
          <PasswordInput autoComplete="new-password" {...bind("password")} />
        </Field>
        {errors.form && <p role="alert" className="text-sm font-medium text-neg">{errors.form}</p>}
        <Button type="submit" className="w-full" disabled={loading}>{loading ? "Creating account…" : "Create account"}</Button>
      </form>
      <p className="mt-6 text-center text-[15px] text-muted">
        Already registered? <Link to="/login" className="font-semibold text-accent-ink">Sign in</Link>
      </p>
    </AuthShell>
  );
}
