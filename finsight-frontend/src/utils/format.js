export const fmtLKR = (n) =>
  new Intl.NumberFormat("en-LK", {
    style: "currency", currency: "LKR", maximumFractionDigits: 0,
  }).format(n);

// Shows cents only when there are any, so 1,250.50 is never displayed as 1,251
export const fmtExact = (n) =>
  new Intl.NumberFormat("en-LK", {
    style: "currency", currency: "LKR",
    minimumFractionDigits: Number.isInteger(Number(n)) ? 0 : 2, maximumFractionDigits: 2,
  }).format(n);

const compact = new Intl.NumberFormat("en", { notation: "compact", maximumFractionDigits: 1 });
export const fmtCompact = (n) => compact.format(n); // 12.5K

export const shortDate = (iso) =>
  new Date(iso + "T00:00:00").toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric" });

export const friendlyDate = (iso) => {
  const d = new Date(iso + "T00:00:00");
  const today = new Date(); today.setHours(0, 0, 0, 0);
  const diff = Math.round((today - d) / 86400000);
  if (diff === 0) return "Today";
  if (diff === 1) return "Yesterday";
  return d.toLocaleDateString("en-GB", { day: "numeric", month: "long", year: d.getFullYear() !== today.getFullYear() ? "numeric" : undefined });
};

// Local calendar date. toISOString() would give the UTC date, which in Sri Lanka
// is still yesterday until 5:30 in the morning.
export const todayISO = (d = new Date()) =>
  [d.getFullYear(), d.getMonth() + 1, d.getDate()].map((n) => String(n).padStart(2, "0")).join("-");

/** The first dates of a repeating transaction. Matches the backend: the 31st becomes the last day of shorter months. */
export const upcomingDates = (iso, frequency, count) => {
  const [y, m, d] = iso.split("-").map(Number);
  return Array.from({ length: count }, (_, i) => {
    if (frequency === "DAILY" || frequency === "WEEKLY") return todayISO(new Date(y, m - 1, d + i * (frequency === "WEEKLY" ? 7 : 1)));
    const month = m - 1 + i * (frequency === "YEARLY" ? 12 : 1);
    return todayISO(new Date(y, month, Math.min(d, new Date(y, month + 1, 0).getDate())));
  });
};

/** Shapes a transfer like a transaction, so lists can show both. */
export const transferRow = (t) => ({
  ...t, type: "TRANSFER", transactionDate: t.transferDate,
  description: `${t.fromAccountName ?? "Deleted account"} → ${t.toAccountName ?? "Deleted account"}`,
});

export const initials = (name) => name?.trim().split(/\s+/).map((w) => w[0]).slice(0, 2).join("").toUpperCase() || "?";
