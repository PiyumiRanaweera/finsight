import { useCallback, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { ChartPie } from "lucide-react";
import { Area, AreaChart, Bar, BarChart, CartesianGrid, Cell, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import client from "../api/client";
import ErrorState from "../components/ErrorState";
import { CategoryIcon } from "../components/icons";
import MonthStepper, { thisMonth } from "../components/MonthStepper";
import SectionTabs from "../components/SectionTabs";
import { Card, Empty, PageHeader, Segmented, Skeleton } from "../components/ui";
import { fmtCompact, fmtExact, fmtLKR } from "../utils/format";
import { useLoad } from "../utils/useLoad";

const axis = { axisLine: false, tickLine: false, tick: { fontSize: 12, fill: "var(--muted)" } };
const tooltip = {
  contentStyle: { background: "var(--card)", border: "1px solid var(--line)", borderRadius: 12, fontSize: 14 },
  labelStyle: { color: "var(--muted)" },
  itemStyle: { color: "var(--ink)", padding: 0 },
};
const SLICES = 5; // the rest share one grey slice

function ByCategory({ rows, type }) {
  const all = rows.map((r) => ({ name: r.category, icon: r.icon, value: Number(r.total) }));
  const total = all.reduce((sum, r) => sum + r.value, 0);
  const color = (i) => (i < SLICES ? `var(--slice-${i + 1})` : "var(--slice-other)");
  const rest = all.slice(SLICES).reduce((sum, r) => sum + r.value, 0);
  const slices = rest > 0 ? [...all.slice(0, SLICES), { name: "Other", value: rest }] : all;
  const share = (v) => { const p = (v / total) * 100; return p > 0 && p < 1 ? "<1%" : `${Math.round(p)}%`; };

  return (
    <Card>
      <div className="relative mx-auto size-52" aria-hidden="true">
        <ResponsiveContainer>
          <PieChart>
            <Pie data={slices} dataKey="value" nameKey="name" innerRadius="68%" outerRadius="100%" startAngle={90} endAngle={-270}
              stroke="var(--card)" strokeWidth={slices.length > 1 ? 2 : 0} isAnimationActive={false}>
              {slices.map((s, i) => <Cell key={s.name} fill={color(i)} />)}
            </Pie>
            <Tooltip {...tooltip} formatter={(v) => fmtExact(v)} wrapperStyle={{ zIndex: 1 }} />
          </PieChart>
        </ResponsiveContainer>
        <div className="pointer-events-none absolute inset-0 grid place-content-center text-center">
          <span className="text-sm text-muted">{type === "INCOME" ? "Received" : "Spent"}</span>
          <span className="text-xl font-bold">{total < 1e6 ? fmtLKR(total) : `LKR ${fmtCompact(total)}`}</span>
        </div>
      </div>
      <ul className="mt-6 space-y-4">
        {all.map((c, i) => (
          <li key={c.name}>
            <div className="mb-1.5 flex items-center gap-2 text-[15px]">
              <span className="text-muted"><CategoryIcon name={c.name === "Uncategorized" ? null : c.name} icon={c.icon} size={18} /></span>
              <span className="min-w-0 flex-1 truncate font-medium">{c.name}</span>
              <span className="font-semibold tabular-nums">{fmtLKR(c.value)}</span>
              <span className="w-10 text-right text-sm tabular-nums text-muted">{share(c.value)}</span>
            </div>
            <div className="h-2 overflow-hidden rounded-full bg-line">
              <div className="h-full rounded-full" style={{ width: `${(c.value / total) * 100}%`, background: color(i) }} />
            </div>
          </li>
        ))}
      </ul>
    </Card>
  );
}

function Trend({ trend }) {
  const rows = trend.map((t) => ({ ...t, month: t.month[0] + t.month.slice(1).toLowerCase() }));
  return (
    <Card>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <h2 className="font-semibold">Last 6 months</h2>
        <div className="flex gap-4 text-sm text-muted">
          <span className="flex items-center gap-1.5"><i className="size-2.5 rounded-sm bg-[var(--series-income)]" /> Income</span>
          <span className="flex items-center gap-1.5"><i className="size-2.5 rounded-sm bg-[var(--series-expense)]" /> Expenses</span>
        </div>
      </div>
      <div className="h-52" aria-hidden="true">
        <ResponsiveContainer>
          <BarChart data={rows} barGap={2} barCategoryGap="28%" margin={{ top: 4, right: 0, bottom: 0, left: 0 }}>
            <CartesianGrid vertical={false} stroke="var(--line)" />
            <XAxis dataKey="month" {...axis} />
            <YAxis width={44} {...axis} tickFormatter={fmtCompact} tickCount={4} />
            <Tooltip {...tooltip} cursor={{ fill: "var(--line)", opacity: 0.4 }} formatter={(v) => fmtExact(v)} />
            <Bar dataKey="income" name="Income" fill="var(--series-income)" radius={[4, 4, 0, 0]} maxBarSize={20} isAnimationActive={false} />
            <Bar dataKey="expenses" name="Expenses" fill="var(--series-expense)" radius={[4, 4, 0, 0]} maxBarSize={20} isAnimationActive={false} />
          </BarChart>
        </ResponsiveContainer>
      </div>
      {/* The wrapper is what hides it: a table itself ignores the 1px width */}
      <div className="sr-only"><table>
        <caption>Income and expenses for the last 6 months</caption>
        <thead><tr><th>Month</th><th>Income</th><th>Expenses</th></tr></thead>
        <tbody>{rows.map((r) => <tr key={r.month}><td>{r.month}</td><td>{fmtExact(r.income)}</td><td>{fmtExact(r.expenses)}</td></tr>)}</tbody>
      </table></div>
    </Card>
  );
}

function Balance({ daily, period }) {
  // Days that haven't happened yet would only draw a flat line
  const now = thisMonth();
  const current = now.year === period.year && now.month === period.month;
  const days = current ? daily.filter((d) => d.day <= new Date().getDate()) : daily;
  return (
    <Card>
      <h2 className="mb-4 font-semibold">Balance by day</h2>
      <div className="h-44" aria-hidden="true">
        <ResponsiveContainer>
          <AreaChart data={days} margin={{ top: 4, right: 4, bottom: 0, left: 0 }}>
            <CartesianGrid vertical={false} stroke="var(--line)" />
            <XAxis dataKey="day" {...axis} interval="preserveStartEnd" minTickGap={28} />
            <YAxis width={44} {...axis} tickFormatter={fmtCompact} tickCount={4} />
            <Tooltip {...tooltip} formatter={(v) => [fmtExact(v), "Balance"]} labelFormatter={(d) => `Day ${d}`} />
            {/* Stepped, because a balance jumps on the day of a transaction */}
            <Area type="stepAfter" dataKey="balance" stroke="var(--series-expense)" strokeWidth={2}
              fill="var(--series-expense)" fillOpacity={0.1} activeDot={{ r: 5 }} isAnimationActive={false} />
          </AreaChart>
        </ResponsiveContainer>
      </div>
      <p className="sr-only">Balance ends at {fmtExact(days.at(-1)?.balance ?? 0)}.</p>
    </Card>
  );
}

export default function Charts() {
  const { version, period, setPeriod } = useOutletContext();
  const [type, setType] = useState("EXPENSE");
  const [yearly, setYearly] = useState(false);

  const fetchAll = useCallback(async () => {
    const [byCategory, daily, trend] = await Promise.all([
      client.get("/transactions/by-category", { params: { type, year: period.year, ...(!yearly && { month: period.month }) } }),
      client.get("/transactions/daily-balances", { params: period }),
      client.get("/transactions/trend"),
    ]);
    return { byCategory: byCategory.data, daily: daily.data, trend: trend.data };
  }, [type, yearly, period]);
  const { data, error, reload } = useLoad(fetchAll, version);

  return (
    <>
      <PageHeader title="Charts" />
      <SectionTabs section="activity" />
      <div className="mb-4 flex gap-2">
        <MonthStepper value={period} onChange={setPeriod} yearly={yearly} className="min-w-0 flex-1" />
        <select aria-label="Period" className="min-h-11 rounded-xl border border-line bg-card px-2 text-sm font-semibold"
          value={yearly ? "year" : "month"} onChange={(e) => setYearly(e.target.value === "year")}>
          <option value="month">Month</option>
          <option value="year">Year</option>
        </select>
      </div>
      <div className="mb-4">
        <Segmented label="Type" value={type} onChange={setType}
          options={[{ value: "EXPENSE", label: "Expenses" }, { value: "INCOME", label: "Income" }]} />
      </div>

      {error ? <ErrorState message={error} onRetry={reload} /> : !data ? <Skeleton heights={[420, 230]} /> : (
        <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
          {data.byCategory.length > 0 ? <ByCategory rows={data.byCategory} type={type} />
            : <Empty icon={ChartPie} title={type === "INCOME" ? "No income" : "No expenses"} text={`Nothing recorded for this ${yearly ? "year" : "month"}.`} />}
          <div className="grid min-w-0 grid-cols-1 gap-4">
            <Trend trend={data.trend} />
            {!yearly && <Balance daily={data.daily} period={period} />}
          </div>
        </div>
      )}
    </>
  );
}
