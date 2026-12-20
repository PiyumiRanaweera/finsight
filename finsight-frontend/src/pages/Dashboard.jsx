import { useCallback, useState } from "react";
import { Link, useOutletContext } from "react-router-dom";
import toast from "../utils/toast";
import { ArrowDownLeft, ArrowUpRight, Bell, Plus, ReceiptText, Sparkles } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import { useAuth } from "../context/AuthContext";
import ErrorState from "../components/ErrorState";
import { CategoryIcon } from "../components/icons";
import MonthStepper, { thisMonth } from "../components/MonthStepper";
import TransactionRow from "../components/TransactionRow";
import { Button, Card, Empty, Progress, Skeleton } from "../components/ui";
import { fmtExact, fmtLKR, friendlyDate, initials } from "../utils/format";
import { useLoad } from "../utils/useLoad";

function Insights({ period }) {
  const [text, setText] = useState("");
  const [loading, setLoading] = useState(false);

  const analyze = async () => {
    setLoading(true);
    try {
      const { data } = await client.get("/ai/insights", { params: period });
      setText(data.insights);
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <Card>
      <h2 className="flex items-center gap-2 font-semibold"><Sparkles size={18} className="text-accent-ink" /> Monthly insights</h2>
      {text
        ? <p className="mt-3 whitespace-pre-line text-[15px] leading-relaxed">{text}</p>
        : <p className="mt-1 text-sm text-muted">A short AI review of this month. Sends these transactions to Google Gemini.</p>}
      <Button variant="secondary" className="mt-4 w-full" onClick={analyze} disabled={loading}>
        {loading ? "Analyzing…" : text ? "Analyze again" : "Analyze this month"}
      </Button>
    </Card>
  );
}

export default function Dashboard() {
  const { user } = useAuth();
  const { version, openTransaction, period, setPeriod, unread } = useOutletContext();

  const fetchAll = useCallback(async () => {
    const [summary, byCategory, budget, recent] = await Promise.all([
      client.get("/transactions/summary", { params: period }),
      client.get("/transactions/by-category", { params: { ...period, type: "EXPENSE" } }),
      client.get("/budgets/overall"),
      client.get("/transactions", { params: period }),
    ]);
    return { summary: summary.data, byCategory: byCategory.data, budget: budget.data, recent: recent.data.slice(0, 5) };
  }, [period]);
  const { data, error, reload } = useLoad(fetchAll, version);

  const hour = new Date().getHours();
  const greeting = hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening";
  const now = thisMonth();
  const current = period.year === now.year && period.month === now.month;
  const budget = data?.budget.monthlyLimit && current ? data.budget : null; // it is only tracked for this month
  const spent = Number(data?.summary.expenses ?? 0);

  return (
    <div className="space-y-4">
      <header className="flex items-center justify-between gap-3">
        <div className="min-w-0">
          <p className="text-sm text-muted">{greeting}</p>
          <h1 className="truncate text-2xl font-bold tracking-tight">{user?.fullName?.split(" ")[0]}</h1>
        </div>
        <div className="flex items-center gap-2 lg:hidden">
          <Link to="/assistant" aria-label="Assistant" className="grid size-11 place-items-center rounded-full border border-line bg-card text-accent-ink"><Sparkles size={20} /></Link>
          <Link to="/notifications" aria-label={unread > 0 ? `Notifications, ${unread} new` : "Notifications"}
            className="relative grid size-11 place-items-center rounded-full border border-line bg-card text-accent-ink">
            <Bell size={20} />
            {unread > 0 && (
              <span className="absolute -top-1 -right-1 min-w-5 rounded-full bg-accent px-1 text-center text-xs leading-5 font-semibold text-white">{unread > 9 ? "9+" : unread}</span>
            )}
          </Link>
          <Link to="/profile" aria-label="Profile" className="grid size-11 place-items-center rounded-full bg-hero text-sm font-semibold text-white">{initials(user?.fullName)}</Link>
        </div>
      </header>

      <MonthStepper value={period} onChange={setPeriod} />

      {error ? <ErrorState message={error} onRetry={reload} /> : !data ? <Skeleton heights={[190, 220, 260]} /> : (
        <>
          <section className="rounded-3xl bg-hero p-6 text-white">
            <p className="text-sm text-white/75">Total balance</p>
            <p className="mt-1 break-words text-4xl font-bold tracking-tight">{fmtExact(data.summary.closingBalance)}</p>
            <p className="mt-1.5 text-sm text-white/75">{fmtLKR(data.summary.openingBalance)} carried over</p>
            <dl className="mt-6 grid grid-cols-2 gap-4 border-t border-white/15 pt-4">
              <div>
                <dt className="flex items-center gap-1.5 text-sm text-white/75"><ArrowDownLeft size={16} /> Income</dt>
                <dd className="mt-0.5 text-lg font-semibold">{fmtLKR(data.summary.income)}</dd>
              </div>
              <div>
                <dt className="flex items-center gap-1.5 text-sm text-white/75"><ArrowUpRight size={16} /> Expenses</dt>
                <dd className="mt-0.5 text-lg font-semibold">{fmtLKR(data.summary.expenses)}</dd>
              </div>
            </dl>
          </section>

          {budget && (
            <Link to="/budgets" className="block rounded-2xl border border-line bg-card p-5 active:bg-page">
              <span className="mb-2 flex justify-between text-[15px]">
                <span className="font-semibold">Monthly budget</span>
                <span className={budget.status === "OVER" ? "text-neg" : "text-muted"}>
                  {fmtLKR(Math.abs(budget.monthlyLimit - budget.spent))} {budget.status === "OVER" ? "over" : "left"}
                </span>
              </span>
              <Progress percent={budget.percentUsed} className={{ OVER: "bg-neg", AT_RISK: "bg-warn", ON_TRACK: "bg-pos" }[budget.status]} />
            </Link>
          )}

          {data.recent.length === 0 ? (
            <Empty icon={ReceiptText} title="Nothing recorded this month" text="Add a transaction, or import a bank statement from Activity.">
              <Button onClick={() => openTransaction()}><Plus size={18} /> Add transaction</Button>
            </Empty>
          ) : (
            <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
              <Card>
                <div className="mb-2 flex items-center justify-between">
                  <h2 className="font-semibold">Where it went</h2>
                  <Link to="/charts" className="-my-2 -mr-2 grid min-h-11 place-items-center px-2 text-sm font-semibold text-accent-ink">Charts</Link>
                </div>
                {data.byCategory.length === 0 && <p className="text-sm text-muted">No expenses this month.</p>}
                <ul className="space-y-4">
                  {data.byCategory.slice(0, 5).map((c) => (
                    <li key={c.category}>
                      <div className="mb-1.5 flex items-center gap-2 text-[15px]">
                        <span className="text-muted"><CategoryIcon name={c.category === "Uncategorized" ? null : c.category} icon={c.icon} size={18} /></span>
                        <span className="min-w-0 flex-1 truncate font-medium">{c.category}</span>
                        <span className="font-semibold tabular-nums">{fmtLKR(c.total)}</span>
                        <span className="w-10 text-right text-sm tabular-nums text-muted">{Math.round((c.total / spent) * 100)}%</span>
                      </div>
                      <Progress percent={(c.total / spent) * 100} className="bg-[var(--series-expense)]" />
                    </li>
                  ))}
                </ul>
              </Card>

              <Card className="!p-0">
                <div className="flex items-center justify-between px-5 pt-5 pb-2">
                  <h2 className="font-semibold">Recent activity</h2>
                  <Link to="/transactions" className="-my-2 -mr-2 grid min-h-11 place-items-center px-2 text-sm font-semibold text-accent-ink">See all</Link>
                </div>
                <div className="pb-2">
                  {data.recent.map((tx) => (
                    <TransactionRow key={tx.id} tx={tx} detail={friendlyDate(tx.transactionDate)} onClick={() => openTransaction(tx)} />
                  ))}
                </div>
              </Card>
            </div>
          )}
          {/* Keyed by month, so one month's review never shows under another */}
          {data.recent.length > 0 && <Insights key={`${period.year}-${period.month}`} period={period} />}
        </>
      )}
    </div>
  );
}
