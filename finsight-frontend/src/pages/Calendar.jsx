import { useCallback, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { Plus } from "lucide-react";
import client from "../api/client";
import ErrorState from "../components/ErrorState";
import MonthStepper from "../components/MonthStepper";
import SectionTabs from "../components/SectionTabs";
import TransactionRow from "../components/TransactionRow";
import { Button, Card, PageHeader, Skeleton } from "../components/ui";
import { fmtCompact, fmtLKR, friendlyDate, todayISO } from "../utils/format";
import { useLoad } from "../utils/useLoad";

const WEEKDAYS = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];

export default function Calendar() {
  const { version, openTransaction, period, setPeriod } = useOutletContext();
  const [chosen, setChosen] = useState(todayISO);
  const fetchMonth = useCallback(async () => (await client.get("/transactions", { params: period })).data, [period]);
  const { data, error, reload } = useLoad(fetchMonth, version);

  const first = new Date(period.year, period.month - 1, 1);
  const length = new Date(period.year, period.month, 0).getDate();
  const dates = Array.from({ length }, (_, i) => todayISO(new Date(period.year, period.month - 1, i + 1)));
  // After moving to another month: today if it's in there, otherwise nothing
  const selected = [chosen, todayISO()].find((date) => dates.includes(date));

  const days = {};
  for (const tx of data ?? []) {
    const day = (days[tx.transactionDate] ??= { EXPENSE: 0, INCOME: 0, list: [] });
    day[tx.type] += Number(tx.amount);
    day.list.push(tx);
  }

  return (
    <>
      <PageHeader title="Calendar" />
      <SectionTabs section="activity" />
      <MonthStepper value={period} onChange={setPeriod} className="mb-4" />

      {error ? <ErrorState message={error} onRetry={reload} /> : !data ? <Skeleton heights={[360, 90]} /> : (
        <div className="space-y-5 lg:grid lg:grid-cols-[3fr_2fr] lg:gap-6 lg:space-y-0">
          <div>
            <div className="mb-2 grid grid-cols-7 text-center text-xs font-medium text-muted" aria-hidden="true">
              {WEEKDAYS.map((d) => <span key={d}>{d}</span>)}
            </div>
            <div className="grid grid-cols-7 gap-1">
              {dates.map((date, i) => {
                const day = days[date];
                const label = [friendlyDate(date), day?.EXPENSE && `spent ${fmtLKR(day.EXPENSE)}`, day?.INCOME && `received ${fmtLKR(day.INCOME)}`];
                return (
                  <button key={date} type="button" aria-pressed={selected === date} aria-label={label.filter(Boolean).join(", ")}
                    onClick={() => setChosen(date)} style={i === 0 ? { gridColumnStart: first.getDay() + 1 } : undefined}
                    className={`flex h-16 min-w-0 flex-col items-center rounded-xl border bg-card pt-1.5 lg:h-20 ${selected === date ? "border-accent-ink ring-1 ring-accent-ink" : "border-line"}`}>
                    <span className={`grid size-6 place-items-center rounded-full text-sm font-medium ${date === todayISO() ? "bg-accent text-white" : ""}`}>{i + 1}</span>
                    {day?.EXPENSE > 0 && <span className="text-[11px] leading-tight tabular-nums text-neg">−{fmtCompact(day.EXPENSE)}</span>}
                    {day?.INCOME > 0 && <span className="text-[11px] leading-tight tabular-nums text-pos">+{fmtCompact(day.INCOME)}</span>}
                  </button>
                );
              })}
            </div>
          </div>

          {selected ? (
            <section>
              <div className="mb-2 flex items-center justify-between pl-1">
                <h2 className="font-semibold">{friendlyDate(selected)}</h2>
                <Button variant="secondary" className="!min-h-11 !px-4" onClick={() => openTransaction({ transactionDate: selected })}><Plus size={18} /> Add</Button>
              </div>
              <Card className="divide-y divide-line overflow-hidden !p-0">
                {days[selected]?.list.map((tx) => <TransactionRow key={tx.id} tx={tx} onClick={() => openTransaction(tx)} />)
                  ?? <p className="p-5 text-center text-sm text-muted">Nothing recorded on this day.</p>}
              </Card>
            </section>
          ) : <p className="text-center text-sm text-muted">Choose a day to see its transactions.</p>}
        </div>
      )}
    </>
  );
}
