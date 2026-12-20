import { useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Link } from "react-router-dom";
import { ChevronLeft, X } from "lucide-react";

const VARIANTS = {
  primary: "bg-accent text-white",
  secondary: "bg-accent-soft text-accent-ink",
  outline: "border border-line bg-card text-ink",
  danger: "border border-line bg-card text-neg",
};

export function Button({ variant = "primary", className = "", type = "button", ...props }) {
  return (
    <button type={type} {...props}
      className={`inline-flex min-h-12 items-center justify-center gap-2 rounded-xl px-5 text-[15px] font-semibold transition active:scale-[0.98] disabled:opacity-50 ${VARIANTS[variant]} ${className}`} />
  );
}

export function IconButton({ label, className = "", ...props }) {
  return (
    <button type="button" aria-label={label} {...props}
      className={`grid size-11 shrink-0 place-items-center rounded-full text-muted transition active:bg-line hover:text-ink ${className}`} />
  );
}

/** The large amount at the top of a form. */
export function AmountInput({ value, onChange }) {
  return (
    <label className="flex items-baseline justify-center gap-2 py-1">
      <span className="text-lg font-medium text-muted">LKR</span>
      <input type="number" inputMode="decimal" step="0.01" min="0.01" required placeholder="0" aria-label="Amount"
        value={value} onChange={(e) => onChange(e.target.value)} style={{ width: `${Math.max(value.length, 1) + 1}ch` }}
        className="max-w-[75%] [appearance:textfield] bg-transparent text-5xl font-bold tracking-tight outline-none placeholder:text-muted [&::-webkit-inner-spin-button]:appearance-none" />
    </label>
  );
}

export function Card({ className = "", ...props }) {
  return <section {...props} className={`min-w-0 rounded-2xl border border-line bg-card p-5 ${className}`} />;
}

export function Field({ label, error, children }) {
  return (
    <label className="block cursor-default">
      <span className="mb-1.5 block text-sm font-medium text-muted">{label}</span>
      {children}
      {error && <span className="mt-1 block text-sm text-neg">{error}</span>}
    </label>
  );
}

/** back: where the arrow leads on a phone, for pages that aren't in the tab bar. */
export function PageHeader({ title, back, children }) {
  return (
    <header className="mb-5 flex min-h-11 items-center gap-1">
      {back && (
        <Link to={back} aria-label="Back" className="-ml-3 grid size-11 place-items-center rounded-full lg:hidden">
          <ChevronLeft size={24} />
        </Link>
      )}
      <h1 className="flex-1 text-2xl font-bold tracking-tight">{title}</h1>
      {children}
    </header>
  );
}

export function Empty({ icon: Icon, title, text, children }) {
  return (
    <Card className="flex flex-col items-center py-12 text-center">
      <span className="mb-4 grid size-14 place-items-center rounded-2xl bg-accent-soft text-accent-ink"><Icon size={26} /></span>
      <p className="font-semibold">{title}</p>
      <p className="mt-1 max-w-xs text-sm text-muted">{text}</p>
      {children && <div className="mt-5">{children}</div>}
    </Card>
  );
}

export function Skeleton({ heights = [160, 220, 120] }) {
  return (
    <div role="status" aria-label="Loading" className="space-y-4">
      {heights.map((h, i) => <div key={i} className="animate-pulse rounded-2xl bg-line" style={{ height: h }} />)}
    </div>
  );
}

export function Progress({ percent, className = "bg-accent" }) {
  return (
    <div className="h-2 overflow-hidden rounded-full bg-line">
      <div className={`h-full rounded-full transition-all ${className}`} style={{ width: `${percent}%` }} />
    </div>
  );
}

export function Segmented({ options, value, onChange, label }) {
  return (
    <div role="group" aria-label={label} className="flex rounded-xl bg-line p-1">
      {options.map((o) => (
        <button key={o.value} type="button" aria-pressed={value === o.value} onClick={() => onChange(o.value)}
          className={`min-h-10 flex-1 rounded-lg text-sm font-semibold transition ${value === o.value ? "bg-card text-ink shadow-sm" : "text-muted"}`}>
          {o.label}
        </button>
      ))}
    </div>
  );
}

export function Switch({ label, text, on, onToggle, disabled }) {
  return (
    <div className="flex min-h-14 items-center justify-between gap-4 py-2">
      <span>
        <span className="block text-[15px] font-medium">{label}</span>
        {text && <span className="block text-sm text-muted">{text}</span>}
      </span>
      <button type="button" role="switch" aria-checked={on} aria-label={label} onClick={onToggle} disabled={disabled}
        className={`h-8 w-14 shrink-0 rounded-full p-1 transition-colors disabled:opacity-40 ${on ? "bg-accent" : "bg-muted"}`}>
        <span className={`block size-6 rounded-full bg-white transition-transform ${on ? "translate-x-6" : ""}`} />
      </button>
    </div>
  );
}

let openSheets = 0;

/** Slides up from the bottom on phones, and is a centred dialog on larger screens. */
export function Sheet({ title, onClose, children, footer, wide = false }) {
  const panel = useRef(null);

  useEffect(() => {
    // The page behind can't be scrolled, clicked or tabbed into while a sheet is open
    const root = document.getElementById("root");
    const previousFocus = document.activeElement;
    openSheets++;
    root?.setAttribute("inert", "");
    document.body.style.overflow = "hidden";
    panel.current?.focus();
    return () => {
      if (--openSheets === 0) {
        root?.removeAttribute("inert");
        document.body.style.overflow = "";
      }
      previousFocus?.focus?.();
    };
  }, []);

  return createPortal(
    <div className="fixed inset-0 z-50 flex items-end justify-center sm:items-center sm:p-6"
      onKeyDown={(e) => { if (e.key === "Escape") { e.stopPropagation(); onClose(); } }}>
      <div className="absolute inset-0 bg-black/50" onClick={onClose} />
      <div ref={panel} tabIndex={-1} role="dialog" aria-modal="true" aria-label={title}
        className={`animate-sheet relative flex max-h-[92dvh] w-full flex-col rounded-t-3xl bg-card text-ink outline-none sm:rounded-3xl ${wide ? "sm:max-w-3xl" : "sm:max-w-md"}`}>
        <div className="flex items-center py-3 pl-5 pr-3">
          <h2 className="flex-1 text-lg font-bold">{title}</h2>
          <IconButton label="Close" onClick={onClose}><X size={22} /></IconButton>
        </div>
        <div className="flex-1 overflow-y-auto overscroll-contain px-5 pb-5">{children}</div>
        {footer && <div className="flex gap-3 border-t border-line px-5 pt-4 pb-[max(1rem,env(safe-area-inset-bottom))]">{footer}</div>}
      </div>
    </div>,
    document.body,
  );
}

export function Confirm({ title, text, action, onConfirm, onClose }) {
  const [busy, setBusy] = useState(false);
  const confirm = async () => {
    setBusy(true);
    try { await onConfirm(); } finally { setBusy(false); }
  };
  return (
    <Sheet title={title} onClose={onClose} footer={<>
      <Button variant="outline" className="flex-1" onClick={onClose}>Cancel</Button>
      <Button variant="danger" className="flex-1" onClick={confirm} disabled={busy}>{action}</Button>
    </>}>
      <p className="text-muted">{text}</p>
    </Sheet>
  );
}
