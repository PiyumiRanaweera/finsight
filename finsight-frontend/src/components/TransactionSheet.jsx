import { useState } from "react";
import { Link } from "react-router-dom";
import toast from "../utils/toast";
import { ArrowDown, Camera, Sparkles, Trash2 } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import { todayISO } from "../utils/format";
import { useLoad } from "../utils/useLoad";
import { CategoryIcon } from "./icons";
import { AmountInput, Button, Confirm, Field, Segmented, Sheet } from "./ui";

const LAST_ACCOUNT = "lastAccount";
const TYPES = [{ value: "EXPENSE", label: "Expense" }, { value: "INCOME", label: "Income" }, { value: "TRANSFER", label: "Transfer" }];

const fetchChoices = async () => {
  const [categories, accounts] = await Promise.all([client.get("/categories"), client.get("/accounts")]);
  return { categories: categories.data, accounts: accounts.data };
};

const readBase64 = (file) => new Promise((resolve, reject) => {
  const reader = new FileReader();
  reader.onload = () => resolve(reader.result.split(",")[1]);
  reader.onerror = reject;
  reader.readAsDataURL(file);
});

function CategoryGrid({ categories, value, onChange }) {
  return (
    <div role="group" aria-label="Category" className="grid grid-cols-4 gap-x-1 gap-y-3">
      {categories.map((c) => {
        const selected = value === c.id;
        return (
          <button key={c.id} type="button" aria-pressed={selected} onClick={() => onChange(selected ? null : c.id)}
            className="flex min-w-0 flex-col items-center gap-1.5">
            <span className={`grid size-13 place-items-center rounded-full transition ${selected ? "bg-accent text-white" : "bg-accent-soft text-accent-ink"}`}>
              <CategoryIcon name={c.name} icon={c.icon} size={22} />
            </span>
            <span className={`line-clamp-2 w-full break-words text-center text-xs ${selected ? "font-semibold" : "text-muted"}`}>{c.name}</span>
          </button>
        );
      })}
    </div>
  );
}

function TransferFields({ form, set, editing, accounts, onClose }) {
  // Editing must stay possible after one of the accounts was deleted
  if (accounts.length < 2 && !editing) {
    return (
      <div className="rounded-2xl bg-page p-5 text-center">
        <p className="text-sm text-muted">Transfers move money between two of your accounts, such as bank to cash.</p>
        <Link to="/accounts" onClick={onClose} className="mt-2 inline-flex min-h-11 items-center font-semibold text-accent-ink">Set up accounts</Link>
      </div>
    );
  }
  const select = (key, label, gone) => (
    <Field label={label}>
      <select className="input" required={!gone} value={form[key] ?? ""}
        onChange={(e) => set({ [key]: e.target.value ? Number(e.target.value) : null })}>
        <option value="">{gone ? "Deleted account" : "Choose an account"}</option>
        {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
      </select>
    </Field>
  );
  return (
    <div>
      {select("fromAccountId", "From", editing && editing.fromAccountId == null)}
      <ArrowDown size={20} className="mx-auto mt-3 -mb-3 text-muted" aria-hidden="true" />
      {select("toAccountId", "To", editing && editing.toAccountId == null)}
    </div>
  );
}

/** tx: a transaction or transfer to edit when it has an id, otherwise starting values for a new one. */
export default function TransactionSheet({ tx, onClose, onSaved }) {
  const editing = tx.id ? tx : null;
  const { data, error } = useLoad(fetchChoices);
  const { categories = [], accounts = [] } = data ?? {};
  const [form, setForm] = useState(() => ({
    amount: editing ? String(tx.amount) : "",
    type: tx.type ?? "EXPENSE",
    description: (tx.type === "TRANSFER" ? tx.note : tx.description) ?? "",
    transactionDate: tx.transactionDate ?? todayISO(),
    categoryId: tx.categoryId ?? null,
    accountId: editing ? tx.accountId ?? null : undefined, // undefined = not chosen yet
    fromAccountId: tx.fromAccountId ?? null,
    toAccountId: tx.toAccountId ?? null,
  }));
  const [busy, setBusy] = useState(""); // "", "save", "scan" or "suggest"
  const [confirming, setConfirming] = useState(false);
  const set = (change) => setForm((f) => ({ ...f, ...change }));

  const transfer = form.type === "TRANSFER";
  const path = transfer ? "/transfers" : "/transactions";
  const noun = transfer ? "transfer" : "transaction";
  const choices = categories.filter((c) => c.type === form.type || c.id === form.categoryId);
  // New entries start with the account used last time
  const lastAccount = Number(localStorage.getItem(LAST_ACCOUNT));
  const accountId = form.accountId !== undefined ? form.accountId : accounts.find((a) => a.id === lastAccount)?.id ?? null;

  const setType = (type) => {
    const category = categories.find((c) => c.id === form.categoryId);
    set({ type, categoryId: category?.type === type ? category.id : null });
  };

  const run = async (name, action, fallback) => {
    setBusy(name);
    try {
      await action();
    } catch (err) {
      toast.error(errorMessage(err, fallback));
    } finally {
      setBusy("");
    }
  };

  const suggest = () => run("suggest", async () => {
    const { data: answer } = await client.post("/ai/suggest-category", { description: form.description, type: form.type });
    const match = categories.find((c) => c.name === answer.category);
    if (match) set({ categoryId: match.id });
    else toast.info("No category fits. Please choose one.");
  }, "Couldn't suggest a category");

  const scan = (e) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // allow choosing the same file again
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      toast.error("Image too large (max 5MB)");
      return;
    }
    void run("scan", async () => {
      const { data: receipt } = await client.post("/ai/scan-receipt", { image: await readBase64(file), mimeType: file.type });
      const match = categories.find((c) => c.name === receipt.category);
      setForm((f) => ({
        ...f,
        type: "EXPENSE",
        amount: receipt.amount != null ? String(receipt.amount) : f.amount,
        description: receipt.merchant ?? f.description,
        transactionDate: receipt.date ?? f.transactionDate,
        categoryId: match?.id ?? f.categoryId,
      }));
      toast.success("Receipt read. Check the details.");
    }, "Couldn't read the receipt");
  };

  const save = (e) => {
    e.preventDefault();
    void run("save", async () => {
      const amount = parseFloat(form.amount);
      const text = form.description.trim();
      const payload = transfer
        ? { amount, transferDate: form.transactionDate, fromAccountId: form.fromAccountId, toAccountId: form.toAccountId, note: text || null }
        : {
            amount, type: form.type, transactionDate: form.transactionDate, categoryId: form.categoryId, accountId,
            description: text || categories.find((c) => c.id === form.categoryId)?.name || (form.type === "INCOME" ? "Income" : "Expense"),
          };
      if (editing) await client.put(`${path}/${editing.id}`, payload);
      else await client.post(path, payload);
      if (!transfer && !editing && accounts.length > 0) localStorage.setItem(LAST_ACCOUNT, accountId ?? "");
      toast.success(editing ? "Changes saved" : `${transfer ? "Transfer" : "Transaction"} added`);
      onSaved();
      onClose();
    });
  };

  const remove = async () => {
    try {
      await client.delete(`${path}/${editing.id}`);
      toast.success(`${transfer ? "Transfer" : "Transaction"} deleted`);
      onSaved();
      onClose();
    } catch (err) {
      toast.error(errorMessage(err));
      setConfirming(false);
    }
  };

  return (
    <>
      <Sheet title={`${editing ? "Edit" : "Add"} ${noun}`} onClose={onClose} footer={<>
        {editing && <Button variant="danger" aria-label={`Delete ${noun}`} onClick={() => setConfirming(true)}><Trash2 size={19} /></Button>}
        <Button type="submit" form="transaction-form" className="flex-1"
          disabled={Boolean(busy) || !data || (transfer && !editing && accounts.length < 2)}>
          {busy === "save" ? "Saving…" : "Save"}
        </Button>
      </>}>
        <form id="transaction-form" onSubmit={save} className="space-y-5">
          {/* A saved transaction can't turn into a transfer, or the other way round */}
          {!(editing && transfer) && (
            <Segmented label="Type" value={form.type} onChange={setType} options={editing ? TYPES.slice(0, 2) : TYPES} />
          )}

          <AmountInput value={form.amount} onChange={(amount) => set({ amount })} />

          {error && <p role="alert" className="text-center text-sm text-neg">{error}</p>}

          {transfer
            ? data && <TransferFields form={form} set={set} editing={editing} accounts={accounts} onClose={onClose} />
            : data && choices.length === 0
              ? <p className="text-center text-sm text-muted">No categories here yet. <Link to="/categories" onClick={onClose} className="inline-flex min-h-11 items-center font-semibold text-accent-ink">Add some</Link></p>
              : <CategoryGrid categories={choices} value={form.categoryId} onChange={(categoryId) => set({ categoryId })} />}

          <div>
            <Field label="Description (optional)">
              <input className="input" maxLength={255} placeholder={transfer ? "Add a note" : "What was it for?"}
                value={form.description} onChange={(e) => set({ description: e.target.value })} />
            </Field>
            {!transfer && form.description.trim() && (
              <button type="button" onClick={suggest} disabled={Boolean(busy)}
                className="mt-1 flex min-h-10 items-center gap-1.5 text-sm font-semibold text-accent-ink disabled:opacity-50">
                <Sparkles size={16} /> {busy === "suggest" ? "Thinking…" : "Suggest a category"}
              </button>
            )}
          </div>

          <Field label="Date">
            <input className="input" type="date" required value={form.transactionDate}
              onChange={(e) => set({ transactionDate: e.target.value })} />
          </Field>

          {!transfer && accounts.length > 0 && (
            <Field label="Account">
              <select className="input" value={accountId ?? ""}
                onChange={(e) => set({ accountId: e.target.value ? Number(e.target.value) : null })}>
                <option value="">No account</option>
                {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
              </select>
            </Field>
          )}

          {!editing && form.type === "EXPENSE" && (
            <div>
              <label className={`flex min-h-12 items-center justify-center gap-2 rounded-xl bg-accent-soft text-[15px] font-semibold text-accent-ink ${busy === "scan" ? "pointer-events-none opacity-60" : ""}`}>
                <Camera size={19} /> {busy === "scan" ? "Reading receipt…" : "Scan a receipt instead"}
                <input type="file" accept="image/*" className="sr-only" onChange={scan} />
              </label>
              <p className="mt-1.5 text-center text-xs text-muted">Scans and suggestions are processed by Google Gemini</p>
            </div>
          )}
        </form>
      </Sheet>

      {confirming && (
        <Confirm title={`Delete ${noun}?`} text={`"${editing.description}" will be removed for good.`} action="Delete"
          onConfirm={remove} onClose={() => setConfirming(false)} />
      )}
    </>
  );
}
