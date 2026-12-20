import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { Pause, Play, Plus, Repeat, Trash2 } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import ErrorState from "../components/ErrorState";
import { CategoryBadge } from "../components/icons";
import SectionTabs from "../components/SectionTabs";
import { AmountInput, Button, Card, Confirm, Empty, Field, PageHeader, Segmented, Sheet, Skeleton } from "../components/ui";
import { fmtExact, shortDate, todayISO, upcomingDates } from "../utils/format";
import toast from "../utils/toast";
import { useLoad } from "../utils/useLoad";

const FREQUENCIES = { DAILY: "Daily", WEEKLY: "Weekly", MONTHLY: "Monthly", YEARLY: "Yearly" };

const fetchAll = async () => {
  const [recurring, categories, accounts] = await Promise.all([client.get("/recurring"), client.get("/categories"), client.get("/accounts")]);
  return { recurring: recurring.data, categories: categories.data, accounts: accounts.data };
};

// The year only matters when it's more than a year away
const friendlyDay = (iso) => {
  const now = new Date();
  return iso < todayISO(new Date(now.getFullYear() + 1, now.getMonth(), now.getDate())) ? shortDate(iso).slice(0, -5) : shortDate(iso);
};
const finished = (r) => r.remaining === 0;

function RecurringSheet({ item, categories, accounts, onClose, onSaved }) {
  const [form, setForm] = useState(() => ({
    type: item?.type ?? "EXPENSE",
    amount: item ? String(item.amount) : "",
    description: item?.description ?? "",
    categoryId: item?.categoryId ?? "",
    accountId: item?.accountId ?? "",
    frequency: item?.frequency ?? "MONTHLY",
    nextDate: item?.nextDate ?? todayISO(),
    limited: item?.remaining != null,
    remaining: String(item?.remaining || 12),
  }));
  const [busy, setBusy] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const set = (change) => setForm((f) => ({ ...f, ...change }));
  const field = (key) => ({ value: form[key], onChange: (e) => set({ [key]: e.target.value }) });

  const run = async (request, message) => {
    setBusy(true);
    try {
      await request();
      toast.success(message);
      onSaved();
      onClose();
    } catch (err) {
      toast.error(errorMessage(err));
      setBusy(false);
      setConfirming(false);
    }
  };

  const save = (e) => {
    e.preventDefault();
    const body = {
      type: form.type, amount: parseFloat(form.amount), description: form.description.trim(), frequency: form.frequency,
      categoryId: Number(form.categoryId) || null, accountId: Number(form.accountId) || null,
      remaining: form.limited ? Number(form.remaining) : null,
      // Left out when unchanged, so an entry added meanwhile isn't added a second time
      nextDate: form.nextDate === item?.nextDate ? null : form.nextDate,
    };
    void run(() => (item ? client.put(`/recurring/${item.id}`, body) : client.post("/recurring", body)),
      item ? "Changes saved" : "Recurring transaction added");
  };

  const times = form.limited ? Number(form.remaining) || 0 : Infinity;
  const dates = form.nextDate ? upcomingDates(form.nextDate, form.frequency, Math.min(3, times)) : [];
  const toggle = item?.active ? "pause" : "resume";

  return (
    <>
      <Sheet title={item ? "Edit recurring" : "New recurring"} onClose={onClose} footer={<>
        {item && <Button variant="danger" aria-label="Delete recurring transaction" onClick={() => setConfirming(true)}><Trash2 size={19} /></Button>}
        {item && !finished(item) && (
          <Button variant="outline" disabled={busy} onClick={() => run(() => client.post(`/recurring/${item.id}/${toggle}`), item.active ? "Paused" : "Resumed")}>
            {item.active ? <><Pause size={18} /> Pause</> : <><Play size={18} /> Resume</>}
          </Button>
        )}
        <Button type="submit" form="recurring-form" className="flex-1" disabled={busy}>Save</Button>
      </>}>
        <form id="recurring-form" onSubmit={save} className="space-y-5">
          <Segmented label="Type" value={form.type} onChange={(type) => set({ type, categoryId: "" })}
            options={[{ value: "EXPENSE", label: "Expense" }, { value: "INCOME", label: "Income" }]} />
          <AmountInput value={form.amount} onChange={(amount) => set({ amount })} />
          <Field label="Description">
            <input className="input" required maxLength={255} placeholder={form.type === "INCOME" ? "For example, salary" : "For example, rent or Netflix"} {...field("description")} />
          </Field>
          <Field label="Category">
            <select className="input" {...field("categoryId")}>
              <option value="">No category</option>
              {categories.filter((c) => c.type === form.type || c.id === item?.categoryId).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </Field>
          {accounts.length > 0 && (
            <Field label="Account">
              <select className="input" {...field("accountId")}>
                <option value="">No account</option>
                {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
              </select>
            </Field>
          )}
          <div className="grid grid-cols-2 gap-3">
            <Field label="Repeats">
              <select className="input !px-3" {...field("frequency")}>
                {Object.entries(FREQUENCIES).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </Field>
            <Field label={item ? "Next date" : "First date"}>
              {/* A date that was already due may stay as it is */}
              <input className="input !px-3" type="date" required min={item && item.nextDate < todayISO() ? item.nextDate : todayISO()} {...field("nextDate")} />
            </Field>
            <Field label="Ends">
              <select className="input !px-3" value={form.limited ? "after" : "never"} onChange={(e) => set({ limited: e.target.value === "after" })}>
                <option value="never">Never</option>
                <option value="after">After</option>
              </select>
            </Field>
            {form.limited && (
              <Field label={item ? "Times left" : "Times"}>
                <input className="input !px-3" type="number" inputMode="numeric" min="1" max="1000" step="1" required {...field("remaining")} />
              </Field>
            )}
          </div>
          <p className="text-sm text-muted">
            Added automatically on {dates.map(shortDate).join(", ")}{times > dates.length ? " and so on" : ""}.
          </p>
        </form>
      </Sheet>
      {confirming && (
        <Confirm title="Stop repeating?" action="Delete" onClose={() => setConfirming(false)}
          text={`"${item.description}" won't be added again. Transactions it already added stay.`}
          onConfirm={() => run(() => client.delete(`/recurring/${item.id}`), "Recurring transaction deleted")} />
      )}
    </>
  );
}

export default function Recurring() {
  const { version, changed } = useOutletContext();
  const { data, error, reload } = useLoad(fetchAll, version);
  const [sheet, setSheet] = useState(null); // { item } while open

  return (
    <>
      <PageHeader title="Recurring">
        {data?.recurring.length > 0 && <Button variant="secondary" className="!min-h-11 !px-4" onClick={() => setSheet({})}><Plus size={18} /> New</Button>}
      </PageHeader>
      <SectionTabs section="plan" />

      {error ? <ErrorState message={error} onRetry={reload} /> : !data ? <Skeleton heights={[240]} />
        : data.recurring.length === 0 ? (
          <Empty icon={Repeat} title="Nothing repeats yet" text="Set up rent, bills, subscriptions or salary once, and they're added on the right day.">
            <Button onClick={() => setSheet({})}><Plus size={18} /> New recurring</Button>
          </Empty>
        ) : (
          <Card className="divide-y divide-line overflow-hidden !p-0">
            {data.recurring.map((r) => (
              <button key={r.id} type="button" onClick={() => setSheet({ item: r })} className="flex w-full items-center gap-3 px-4 py-3 text-left active:bg-page">
                <CategoryBadge name={r.categoryName} icon={r.categoryIcon} />
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-[15px] font-medium">{r.description}</span>
                  <span className="block truncate text-sm text-muted">
                    {FREQUENCIES[r.frequency]} · {finished(r) ? "Finished" : r.active ? `Next ${friendlyDay(r.nextDate)}` : "Paused"}
                  </span>
                </span>
                <span className={`shrink-0 text-[15px] font-semibold tabular-nums ${finished(r) || !r.active ? "text-muted" : r.type === "INCOME" ? "text-pos" : ""}`}>
                  {r.type === "INCOME" ? "+" : "−"}{fmtExact(r.amount)}
                </span>
              </button>
            ))}
          </Card>
        )}

      {sheet && <RecurringSheet item={sheet.item} categories={data.categories} accounts={data.accounts} onClose={() => setSheet(null)} onSaved={changed} />}
    </>
  );
}
