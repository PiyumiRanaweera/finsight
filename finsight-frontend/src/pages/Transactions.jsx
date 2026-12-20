import { useCallback, useState } from "react";
import { useOutletContext } from "react-router-dom";
import toast from "../utils/toast";
import { FileUp, ReceiptText, Search } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import ErrorState from "../components/ErrorState";
import ImportPreview from "../components/ImportPreview";
import MonthStepper from "../components/MonthStepper";
import SectionTabs from "../components/SectionTabs";
import TransactionRow from "../components/TransactionRow";
import { Card, Empty, PageHeader, Skeleton } from "../components/ui";
import { fmtExact, friendlyDate, transferRow } from "../utils/format";
import { useLoad } from "../utils/useLoad";

const SIGN = { INCOME: 1, EXPENSE: -1, TRANSFER: 0 };
const net = (txs) => txs.reduce((sum, t) => sum + SIGN[t.type] * Number(t.amount), 0);

export default function Transactions() {
  const { version, changed, openTransaction, period, setPeriod } = useOutletContext();
  const [all, setAll] = useState(false);
  const [search, setSearch] = useState("");
  const [preview, setPreview] = useState(null);
  const [parsing, setParsing] = useState(false);

  const fetchAll = useCallback(async () => {
    const params = all ? {} : period;
    const [transactions, transfers, categories, accounts] = await Promise.all([
      client.get("/transactions", { params }),
      client.get("/transfers", { params }),
      client.get("/categories"),
      client.get("/accounts"),
    ]);
    return {
      rows: [...transactions.data, ...transfers.data.map(transferRow)],
      categories: categories.data,
      accounts: accounts.data,
    };
  }, [all, period]);
  const { data, error, reload } = useLoad(fetchAll, version);

  const selectCsv = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    setParsing(true);
    try {
      setPreview((await client.post("/import/preview", { csv: await file.text() })).data);
    } catch (err) {
      toast.error(errorMessage(err, "Couldn't read that CSV file"));
    } finally {
      setParsing(false);
    }
  };

  const query = search.trim().toLowerCase();
  const groups = {};
  for (const tx of data?.rows ?? []) {
    if ([tx.description, tx.type === "TRANSFER" ? "transfer" : tx.categoryName ?? "uncategorized", tx.accountName, tx.note].join(" ").toLowerCase().includes(query)) {
      (groups[tx.transactionDate] ??= []).push(tx);
    }
  }
  const dates = Object.keys(groups).sort((a, b) => b.localeCompare(a));

  return (
    <>
      <PageHeader title="Activity">
        <label className={`flex min-h-11 items-center gap-2 rounded-xl border border-line bg-card px-4 text-sm font-semibold ${parsing ? "pointer-events-none opacity-60" : ""}`}>
          <FileUp size={18} /> {parsing ? "Reading…" : "Import CSV"}
          <input type="file" accept=".csv,text/csv" className="sr-only" onChange={selectCsv} />
        </label>
      </PageHeader>

      <SectionTabs section="activity" />

      <div className="mb-5 space-y-3">
        <div className="flex gap-2">
          {all ? <p className="grid min-h-11 flex-1 place-items-center rounded-xl border border-line bg-card text-[15px] font-semibold">All time</p>
            : <MonthStepper value={period} onChange={setPeriod} className="min-w-0 flex-1" />}
          <button type="button" aria-pressed={all} onClick={() => setAll(!all)}
            className="min-h-11 rounded-xl border border-line bg-card px-4 text-sm font-semibold">{all ? "By month" : "All"}</button>
        </div>
        <div className="relative">
          <Search size={19} className="absolute left-4 top-1/2 -translate-y-1/2 text-muted" />
          <input type="search" aria-label="Search transactions" placeholder="Search" className="input !pl-11"
            value={search} onChange={(e) => setSearch(e.target.value)} />
        </div>
      </div>

      {error ? <ErrorState message={error} onRetry={reload} />
        : !data ? <Skeleton heights={[76, 148, 76]} />
        : dates.length === 0 ? (
          <Empty icon={ReceiptText} title="No transactions found"
            text={query ? "Try a different search." : "Tap Add to record one, or import a bank statement."} />
        ) : (
          <div className="space-y-5">
            {dates.map((date) => (
              <section key={date}>
                <div className="mb-2 flex justify-between px-1 text-sm text-muted">
                  <h2 className="font-semibold">{friendlyDate(date)}</h2>
                  <span className="tabular-nums">{fmtExact(net(groups[date]))}</span>
                </div>
                <Card className="divide-y divide-line overflow-hidden !p-0">
                  {groups[date].map((tx) => <TransactionRow key={`${tx.type}-${tx.id}`} tx={tx} onClick={() => openTransaction(tx)} />)}
                </Card>
              </section>
            ))}
          </div>
        )}

      {preview && (
        <ImportPreview preview={preview} categories={data?.categories ?? []} accounts={data?.accounts ?? []} onClose={() => setPreview(null)}
          onImported={() => {
            setPreview(null);
            setAll(true); // a statement can cover any month
            changed();
          }} />
      )}
    </>
  );
}
