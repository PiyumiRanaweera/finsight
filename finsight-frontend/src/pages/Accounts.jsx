import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { ArrowLeftRight, Plus, Trash2, Wallet } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import ErrorState from "../components/ErrorState";
import { ACCOUNT_TYPES, AccountBadge } from "../components/icons";
import { Button, Card, Confirm, Empty, Field, PageHeader, Sheet, Skeleton } from "../components/ui";
import { fmtExact } from "../utils/format";
import toast from "../utils/toast";
import { useLoad } from "../utils/useLoad";

const fetchAccounts = async () => (await client.get("/accounts")).data;
const round = (n) => Math.round(n * 100) / 100;

function AccountSheet({ account, onClose, onSaved }) {
  const [name, setName] = useState(account?.name ?? "");
  const [type, setType] = useState(account?.type ?? "BANK");
  const owed = Boolean(ACCOUNT_TYPES[type].owed);
  // People think of a debt as a positive amount; it is stored as a negative balance
  const [balance, setBalance] = useState(() => (account ? String((owed ? -1 : 1) * account.balance || 0) : ""));
  const [busy, setBusy] = useState(false);
  const [confirming, setConfirming] = useState(false);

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
    const today = (owed ? -1 : 1) * parseFloat(balance);
    // Transactions already count towards an existing account, so only the difference moves its starting point
    const openingBalance = account ? round(account.openingBalance + today - account.balance) : today;
    const body = { name: name.trim(), type, openingBalance };
    void run(() => (account ? client.put(`/accounts/${account.id}`, body) : client.post("/accounts", body)),
      account ? "Account saved" : "Account added");
  };

  return (
    <>
      <Sheet title={account ? "Edit account" : "Add account"} onClose={onClose} footer={<>
        {account && <Button variant="danger" aria-label="Delete account" onClick={() => setConfirming(true)}><Trash2 size={19} /></Button>}
        <Button type="submit" form="account-form" className="flex-1" disabled={busy}>Save</Button>
      </>}>
        <form id="account-form" onSubmit={save} className="space-y-5">
          <Field label="Type">
            <select className="input" value={type} onChange={(e) => setType(e.target.value)}>
              {Object.entries(ACCOUNT_TYPES).map(([value, t]) => <option key={value} value={value}>{t.label}</option>)}
            </select>
          </Field>
          <Field label="Name">
            <input className="input" required maxLength={50} placeholder="For example, HNB savings" value={name} onChange={(e) => setName(e.target.value)} />
          </Field>
          <Field label={owed ? "Amount owed today (LKR)" : "Balance today (LKR)"}>
            <input className="input" type="number" inputMode="decimal" step="0.01" required value={balance} onChange={(e) => setBalance(e.target.value)} />
          </Field>
        </form>
      </Sheet>
      {confirming && (
        <Confirm title={`Delete ${account.name}?`} action="Delete" onClose={() => setConfirming(false)}
          text="Its transactions stay, without an account. Your other accounts keep their balances."
          onConfirm={() => run(() => client.delete(`/accounts/${account.id}`), "Account deleted")} />
      )}
    </>
  );
}

export default function Accounts() {
  const { version, changed, openTransaction } = useOutletContext();
  const { data: accounts, error, reload } = useLoad(fetchAccounts, version);
  const [sheet, setSheet] = useState(null); // { account } while open

  const total = (sign) => (accounts ?? []).reduce((sum, a) => sum + Math.max(sign * a.balance, 0), 0);
  const assets = total(1);
  const debts = total(-1);

  return (
    <>
      <PageHeader title="Accounts" back="/more">
        {accounts?.length > 0 && <Button variant="secondary" className="!min-h-11 !px-4" onClick={() => setSheet({})}><Plus size={18} /> New</Button>}
      </PageHeader>

      {error ? <ErrorState message={error} onRetry={reload} /> : !accounts ? <Skeleton heights={[180, 220]} />
        : accounts.length === 0 ? (
          <Empty icon={Wallet} title="No accounts yet" text="Add your bank, cash, cards and loans to see your net worth and where your money is.">
            <Button onClick={() => setSheet({})}><Plus size={18} /> Add account</Button>
          </Empty>
        ) : (
          <div className="space-y-4">
            <section className="rounded-3xl bg-hero p-6 text-white">
              <p className="text-sm text-white/75">Net worth</p>
              <p className="mt-1 break-words text-4xl font-bold tracking-tight">{fmtExact(round(assets - debts))}</p>
              <dl className="mt-6 grid grid-cols-2 gap-4 border-t border-white/15 pt-4">
                <div><dt className="text-sm text-white/75">You have</dt><dd className="mt-0.5 text-lg font-semibold">{fmtExact(round(assets))}</dd></div>
                <div><dt className="text-sm text-white/75">You owe</dt><dd className="mt-0.5 text-lg font-semibold">{fmtExact(round(debts))}</dd></div>
              </dl>
            </section>
            {accounts.length > 1 && (
              <Button variant="outline" className="w-full" onClick={() => openTransaction({ type: "TRANSFER" })}>
                <ArrowLeftRight size={18} /> Transfer between accounts
              </Button>
            )}
            <Card className="divide-y divide-line overflow-hidden !p-0">
              {accounts.map((a) => (
                <button key={a.id} type="button" onClick={() => setSheet({ account: a })} className="flex w-full items-center gap-3 px-4 py-3 text-left active:bg-page">
                  <AccountBadge type={a.type} />
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-[15px] font-medium">{a.name}</span>
                    <span className="block text-sm text-muted">{ACCOUNT_TYPES[a.type].label}</span>
                  </span>
                  <span className={`shrink-0 text-[15px] font-semibold tabular-nums ${a.balance < 0 ? "text-neg" : ""}`}>{fmtExact(a.balance)}</span>
                </button>
              ))}
            </Card>
            <p className="px-1 text-sm text-muted">A balance changes with the transactions and transfers you record for that account, up to today.</p>
          </div>
        )}

      {sheet && <AccountSheet account={sheet.account} onClose={() => setSheet(null)} onSaved={changed} />}
    </>
  );
}
