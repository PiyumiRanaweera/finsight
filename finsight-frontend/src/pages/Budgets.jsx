import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import toast from "../utils/toast";
import { ChartPie, CircleAlert, CircleCheck, Pencil, Plus, Trash2, TriangleAlert } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import ErrorState from "../components/ErrorState";
import { CategoryBadge } from "../components/icons";
import SectionTabs from "../components/SectionTabs";
import { Button, Card, Empty, Field, PageHeader, Progress, Sheet, Skeleton } from "../components/ui";
import { fmtLKR } from "../utils/format";
import { useLoad } from "../utils/useLoad";

const STATUS = {
  ON_TRACK: { label: "On track", icon: CircleCheck, text: "text-pos", bar: "bg-pos" },
  AT_RISK: { label: "At risk", icon: TriangleAlert, text: "text-warn", bar: "bg-warn" },
  OVER: { label: "Over budget", icon: CircleAlert, text: "text-neg", bar: "bg-neg" },
};

const fetchAll = async () => {
  const [budgets, overall, categories] = await Promise.all([client.get("/budgets"), client.get("/budgets/overall"), client.get("/categories")]);
  return { budgets: budgets.data, overall: overall.data, categories: categories.data };
};

/** overall is the budget for the whole month, shown instead of a category's. */
function BudgetSheet({ budget, overall, categories, onClose, onSaved }) {
  const [categoryId, setCategoryId] = useState(budget?.categoryId ?? "");
  const [limit, setLimit] = useState(String((budget ?? overall)?.monthlyLimit ?? ""));
  const [busy, setBusy] = useState(false);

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
    }
  };
  const save = (e) => {
    e.preventDefault();
    const monthlyLimit = parseFloat(limit);
    void run(() => (overall ? client.put("/budgets/overall", { monthlyLimit })
      : client.put("/budgets", { categoryId: Number(categoryId), monthlyLimit })), "Budget saved");
  };

  return (
    <Sheet title={overall ? "Monthly budget" : budget ? `${budget.categoryName} budget` : "New category budget"} onClose={onClose} footer={<>
      {(budget || overall?.monthlyLimit) && (
        <Button variant="danger" aria-label="Remove budget" disabled={busy}
          onClick={() => run(() => client.delete(overall ? "/budgets/overall" : `/budgets/${budget.id}`), "Budget removed")}><Trash2 size={19} /></Button>
      )}
      <Button type="submit" form="budget-form" className="flex-1" disabled={busy}>Save</Button>
    </>}>
      <form id="budget-form" onSubmit={save} className="space-y-5">
        {overall && <p className="text-sm text-muted">A limit for everything you spend in a month, whatever the category.</p>}
        {!budget && !overall && (
          <Field label="Category">
            <select className="input" required value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
              <option value="">Choose a category</option>
              {categories.filter((c) => c.type === "EXPENSE").map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </Field>
        )}
        <Field label="Monthly limit (LKR)">
          <input className="input" type="number" inputMode="decimal" min="1" step="0.01" required
            value={limit} onChange={(e) => setLimit(e.target.value)} />
        </Field>
      </form>
    </Sheet>
  );
}

export default function Budgets() {
  const { version } = useOutletContext();
  const { data, error, reload } = useLoad(fetchAll, version);
  const [sheet, setSheet] = useState(null); // { budget } or { overall } while open, {} = new

  const available = data?.categories.filter((c) => !data.budgets.some((b) => b.categoryId === c.id)) ?? [];
  const overall = data?.overall.monthlyLimit ? data.overall : null;
  const left = overall ? overall.monthlyLimit - overall.spent : 0;

  return (
    <>
      <PageHeader title="Budgets">
        {data?.budgets.length > 0 && <Button variant="secondary" className="!min-h-11 !px-4" onClick={() => setSheet({})}><Plus size={18} /> New</Button>}
      </PageHeader>
      <SectionTabs section="plan" />

      {error ? <ErrorState message={error} onRetry={reload} /> : !data ? <Skeleton heights={[120, 150, 150]} />
        : (
          <div className="space-y-4">
            {overall ? (
              <button type="button" aria-label="Edit monthly budget" onClick={() => setSheet({ overall })} className="block w-full rounded-3xl bg-hero p-6 text-left text-white">
                <span className="flex items-center justify-between text-sm text-white/75">
                  {left >= 0 ? "Left to spend this month" : "Over your monthly budget"} <Pencil size={16} />
                </span>
                <span className="mt-1 block text-3xl font-bold tracking-tight">{fmtLKR(Math.abs(left))}</span>
                <span className="mt-4 mb-2 block h-2 overflow-hidden rounded-full bg-white/20">
                  <span className="block h-full rounded-full bg-white" style={{ width: `${overall.percentUsed}%` }} />
                </span>
                <span className="block text-sm text-white/75">{fmtLKR(overall.spent)} of {fmtLKR(overall.monthlyLimit)} used</span>
                <span className="block text-sm text-white/75">
                  {STATUS[overall.status].label}. Projected by month end: {fmtLKR(overall.projected)}
                </span>
              </button>
            ) : (
              <Card className="flex flex-col items-start gap-4">
                <div>
                  <h2 className="font-semibold">Set a monthly budget</h2>
                  <p className="mt-1 text-sm text-muted">One limit for everything you spend. You've spent {fmtLKR(data.overall.spent)} this month.</p>
                </div>
                <Button className="w-full" onClick={() => setSheet({ overall: data.overall })}>Set monthly budget</Button>
              </Card>
            )}
            <h2 className="px-1 pt-2 text-sm font-semibold text-muted">By category</h2>
            {data.budgets.length === 0 && (
              <Empty icon={ChartPie} title="No category budgets yet" text="Set a limit for a category and see if you're on pace.">
                <Button variant="secondary" onClick={() => setSheet({})}><Plus size={18} /> New category budget</Button>
              </Empty>
            )}
            <div className="grid gap-4 lg:grid-cols-2">
              {data.budgets.map((b) => {
                const s = STATUS[b.status];
                return (
                  <button key={b.id} type="button" onClick={() => setSheet({ budget: b })}
                    className="rounded-2xl border border-line bg-card p-5 text-left active:bg-page">
                    <span className="mb-4 flex items-center gap-3">
                      <CategoryBadge name={b.categoryName} icon={b.categoryIcon} />
                      <span className="min-w-0 flex-1 truncate font-semibold">{b.categoryName}</span>
                      <span className={`flex items-center gap-1.5 text-sm font-medium ${s.text}`}><s.icon size={16} /> {s.label}</span>
                    </span>
                    <span className="mb-2 flex justify-between text-[15px]">
                      <span className="font-semibold">{fmtLKR(b.spent)}</span>
                      <span className="text-muted">of {fmtLKR(b.monthlyLimit)}</span>
                    </span>
                    <Progress percent={b.percentUsed} className={s.bar} />
                    <span className="mt-3 block text-sm text-muted">Projected by month end: {fmtLKR(b.projected)}</span>
                  </button>
                );
              })}
            </div>
          </div>
        )}

      {sheet && <BudgetSheet budget={sheet.budget} overall={sheet.overall} categories={available} onClose={() => setSheet(null)} onSaved={reload} />}
    </>
  );
}
