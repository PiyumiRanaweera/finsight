import { useState } from "react";
import toast from "../utils/toast";
import { Plus, Target, Trash2 } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import ErrorState from "../components/ErrorState";
import { GOAL_ICONS } from "../components/icons";
import SectionTabs from "../components/SectionTabs";
import { Button, Card, Confirm, Empty, Field, IconButton, PageHeader, Progress, Sheet, Skeleton } from "../components/ui";
import { fmtLKR } from "../utils/format";
import { useLoad } from "../utils/useLoad";

const fetchGoals = async () => (await client.get("/goals")).data;
const longDate = (iso) => new Date(iso + "T00:00:00").toLocaleDateString("en-GB", { day: "numeric", month: "long", year: "numeric" });

function GoalSheet({ onClose, onSaved }) {
  const [form, setForm] = useState({ name: "", emoji: "🚗", targetAmount: "", deadline: "" });
  const [busy, setBusy] = useState(false);

  const save = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      await client.post("/goals", { ...form, targetAmount: parseFloat(form.targetAmount), deadline: form.deadline || null });
      toast.success("Goal created");
      onSaved();
      onClose();
    } catch (err) {
      toast.error(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <Sheet title="New goal" onClose={onClose}
      footer={<Button type="submit" form="goal-form" className="flex-1" disabled={busy}>Create goal</Button>}>
      <form id="goal-form" onSubmit={save} className="space-y-5">
        <Field label="What are you saving for?">
          <input className="input" required maxLength={100} placeholder="New laptop" value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })} />
        </Field>
        <div role="group" aria-label="Icon" className="grid grid-cols-5 gap-2">
          {Object.entries(GOAL_ICONS).map(([emoji, Icon], i) => (
            <button key={emoji} type="button" aria-label={`Icon ${i + 1}`} aria-pressed={form.emoji === emoji}
              onClick={() => setForm({ ...form, emoji })}
              className={`grid h-12 place-items-center rounded-xl border ${form.emoji === emoji ? "border-accent bg-accent text-white" : "border-line text-muted"}`}>
              <Icon size={21} />
            </button>
          ))}
        </div>
        <Field label="Target amount (LKR)">
          <input className="input" type="number" inputMode="decimal" min="1" step="0.01" required value={form.targetAmount}
            onChange={(e) => setForm({ ...form, targetAmount: e.target.value })} />
        </Field>
        <Field label="Target date (optional)">
          <input className="input" type="date" value={form.deadline} onChange={(e) => setForm({ ...form, deadline: e.target.value })} />
        </Field>
      </form>
    </Sheet>
  );
}

function AddMoneySheet({ goal, onClose, onSaved }) {
  const [amount, setAmount] = useState("");
  const [busy, setBusy] = useState(false);

  const save = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      await client.post(`/goals/${goal.id}/add`, { amount: parseFloat(amount) });
      toast.success("Savings updated");
      onSaved();
      onClose();
    } catch (err) {
      toast.error(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <Sheet title={`Add to ${goal.name}`} onClose={onClose}
      footer={<Button type="submit" form="money-form" className="flex-1" disabled={busy}>Add money</Button>}>
      <form id="money-form" onSubmit={save}>
        <Field label="Amount (LKR)">
          <input className="input" type="number" inputMode="decimal" min="0.01" step="0.01" required
            value={amount} onChange={(e) => setAmount(e.target.value)} />
        </Field>
      </form>
    </Sheet>
  );
}

export default function Goals() {
  const { data: goals, error, reload } = useLoad(fetchGoals);
  const [creating, setCreating] = useState(false);
  const [adding, setAdding] = useState(null);
  const [deleting, setDeleting] = useState(null);

  const remove = async () => {
    try {
      await client.delete(`/goals/${deleting.id}`);
      toast.success("Goal deleted");
      reload();
    } catch (err) {
      toast.error(errorMessage(err));
    }
    setDeleting(null);
  };

  return (
    <>
      <PageHeader title="Goals">
        {goals?.length > 0 && <Button variant="secondary" className="!min-h-11 !px-4" onClick={() => setCreating(true)}><Plus size={18} /> New</Button>}
      </PageHeader>
      <SectionTabs section="plan" />

      {error ? <ErrorState message={error} onRetry={reload} /> : !goals ? <Skeleton heights={[190, 190]} />
        : goals.length === 0 ? (
          <Empty icon={Target} title="No goals yet" text="Pick something to save for and track how close you are.">
            <Button onClick={() => setCreating(true)}><Plus size={18} /> New goal</Button>
          </Empty>
        ) : (
          <div className="grid gap-4 lg:grid-cols-2">
            {goals.map((g) => {
              const Icon = GOAL_ICONS[g.emoji] ?? Target;
              return (
                <Card key={g.id}>
                  <div className="mb-4 flex items-center gap-3">
                    <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-accent-soft text-accent-ink"><Icon size={20} /></span>
                    <div className="min-w-0 flex-1">
                      <h2 className="truncate font-semibold">{g.name}</h2>
                      <p className="text-sm text-muted">{g.deadline ? `By ${longDate(g.deadline)}` : "No target date"}</p>
                    </div>
                    <IconButton label={`Delete ${g.name}`} className="-mr-2" onClick={() => setDeleting(g)}><Trash2 size={18} /></IconButton>
                  </div>
                  <div className="mb-2 flex justify-between text-[15px]">
                    <span className="font-semibold">{fmtLKR(g.savedAmount)}</span>
                    <span className="text-muted">of {fmtLKR(g.targetAmount)}</span>
                  </div>
                  <Progress percent={g.progressPercent} />
                  <div className="mt-4 flex items-center justify-between">
                    <span className="text-sm text-muted">{g.progressPercent >= 100 ? "Goal reached" : `${g.progressPercent}% saved`}</span>
                    <Button variant="secondary" className="!min-h-11 !px-4" onClick={() => setAdding(g)}><Plus size={18} /> Add money</Button>
                  </div>
                </Card>
              );
            })}
          </div>
        )}

      {creating && <GoalSheet onClose={() => setCreating(false)} onSaved={reload} />}
      {adding && <AddMoneySheet goal={adding} onClose={() => setAdding(null)} onSaved={reload} />}
      {deleting && <Confirm title="Delete goal?" text={`"${deleting.name}" and its progress will be removed for good.`}
        action="Delete" onConfirm={remove} onClose={() => setDeleting(null)} />}
    </>
  );
}
