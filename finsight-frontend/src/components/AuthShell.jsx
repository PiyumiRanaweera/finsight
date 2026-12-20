import { useState } from "react";
import { Eye, EyeOff } from "lucide-react";
import { Logo } from "./icons";

export function PasswordInput(props) {
  const [visible, setVisible] = useState(false);
  return (
    <span className="relative block">
      <input {...props} type={visible ? "text" : "password"} className="input !pr-13" />
      <button type="button" aria-label={visible ? "Hide password" : "Show password"} onClick={() => setVisible(!visible)}
        className="absolute inset-y-0 right-0 grid w-12 place-items-center text-muted">
        {visible ? <EyeOff size={20} /> : <Eye size={20} />}
      </button>
    </span>
  );
}

export default function AuthShell({ title, subtitle, children }) {
  return (
    <main className="mx-auto flex min-h-dvh max-w-md flex-col justify-center px-6 pt-[calc(env(safe-area-inset-top)+2rem)] pb-[calc(env(safe-area-inset-bottom)+2rem)]">
      <Logo size={56} />
      <h1 className="mt-6 text-3xl font-bold tracking-tight">{title}</h1>
      <p className="mt-1.5 mb-8 text-muted">{subtitle}</p>
      {children}
    </main>
  );
}
