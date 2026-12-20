import { useState } from "react";
import toast from "../utils/toast";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import { fmtExact } from "../utils/format";
import { Button, Field, Sheet } from "./ui";

/** Lets the user correct and choose rows from a parsed bank statement before saving them. */
export default function ImportPreview({ preview, categories, accounts = [], onClose, onImported }) {
  const [rows, setRows] = useState(() => preview.rows.map((r) => ({ ...r, include: !r.duplicate })));
  const [accountId, setAccountId] = useState(null);
  const [importing, setImporting] = useState(false);

  const update = (index, change) =>
    setRows((all) => all.map((r, i) => (i === index ? { ...r, ...change } : r)));

  const selected = rows.filter((r) => r.include);
  const duplicates = rows.filter((r) => r.duplicate).length;

  const confirm = async () => {
    setImporting(true);
    try {
      const { data } = await client.post("/import/confirm", {
        rows: selected.map(({ transactionDate, description, amount, type, categoryId }) =>
          ({ transactionDate, description, amount, type, categoryId, accountId })),
      });
      toast.success(`Imported ${data.imported} ${data.imported === 1 ? "transaction" : "transactions"}`);
      onImported();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setImporting(false);
    }
  };

  const select = "min-h-10 min-w-0 flex-1 rounded-lg border border-line bg-card px-2 text-sm";

  return (
    <Sheet wide title="Import preview" onClose={onClose} footer={<>
      <Button variant="outline" onClick={onClose}>Cancel</Button>
      <Button className="flex-1" onClick={confirm} disabled={importing || selected.length === 0}>
        {importing ? "Importing…" : `Import ${selected.length} ${selected.length === 1 ? "transaction" : "transactions"}`}
      </Button>
    </>}>
      <p className="mb-4 text-sm text-muted">{rows.length} transactions found. Nothing is saved until you import.</p>

      {(preview.warnings.length > 0 || duplicates > 0 || preview.skipped > 0) && (
        <ul className="mb-3 space-y-1 rounded-xl border border-line bg-page px-4 py-3 text-sm">
          {preview.warnings.map((w) => <li key={w} className="text-warn">{w}</li>)}
          {duplicates > 0 && <li>{duplicates} already in your transactions, so left unticked.</li>}
          {preview.skipped > 0 && <li>Lines skipped because they aren't transactions: {preview.skipped}.</li>}
        </ul>
      )}

      {accounts.length > 0 && (
        <Field label="Account these belong to">
          <select className="input" value={accountId ?? ""} onChange={(e) => setAccountId(e.target.value ? Number(e.target.value) : null)}>
            <option value="">No account</option>
            {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
          </select>
        </Field>
      )}

      <ul className="divide-y divide-line">
        {rows.map((row, i) => (
          <li key={i} className={`py-3 ${row.include ? "" : "opacity-60"}`}>
            <label className="flex min-h-10 items-center gap-3">
              <input type="checkbox" className="size-5 shrink-0 accent-[var(--accent)]" checked={row.include}
                aria-label={`Include ${row.description}`} onChange={(e) => update(i, { include: e.target.checked })} />
              <span className="min-w-0 flex-1">
                <span className="block truncate text-[15px] font-medium">{row.description}</span>
                <span className="block text-sm text-muted">{row.transactionDate}</span>
              </span>
              <span className={`font-semibold tabular-nums ${row.type === "INCOME" ? "text-pos" : ""}`}>
                {row.type === "INCOME" ? "+" : "−"}{fmtExact(row.amount)}
              </span>
            </label>
            <div className="mt-2 flex gap-2 pl-8">
              <select className={select} value={row.categoryId ?? ""} aria-label={`Category for ${row.description}`}
                onChange={(e) => update(i, { categoryId: e.target.value ? Number(e.target.value) : null })}>
                <option value="">No category</option>
                {categories.filter((c) => c.type === row.type).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </select>
              <select className={select} value={row.type} aria-label={`Type for ${row.description}`}
                onChange={(e) => update(i, { type: e.target.value, categoryId: null })}>
                <option value="EXPENSE">Expense</option>
                <option value="INCOME">Income</option>
              </select>
            </div>
          </li>
        ))}
      </ul>
    </Sheet>
  );
}
