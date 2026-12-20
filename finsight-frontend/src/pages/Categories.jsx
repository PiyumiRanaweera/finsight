import { useState } from "react";
import toast from "../utils/toast";
import { Pencil, Plus, Tag, Trash2 } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import ErrorState from "../components/ErrorState";
import { CATEGORY_ICONS, CategoryBadge, CategoryIcon, iconKey } from "../components/icons";
import { Button, Card, Confirm, Empty, Field, PageHeader, Segmented, Sheet, Skeleton } from "../components/ui";
import { useLoad } from "../utils/useLoad";

const fetchCategories = async () => (await client.get("/categories")).data;

const SUGGESTED = {
  EXPENSE: ["Food", "Groceries", "Transport", "Bills", "Rent", "Shopping", "Phone", "Health", "Clothing", "Beauty", "Entertainment",
    "Sports", "Education", "Travel", "Kids", "Gifts", "Pets", "Car", "Fuel", "Snacks", "Electronics", "Repairs", "Home", "Donations"],
  INCOME: ["Salary", "Bonus", "Investments", "Part-time", "Other income"],
};

function CategorySheet({ category, type, onClose, onSaved }) {
  const [name, setName] = useState(category?.name ?? "");
  const [icon, setIcon] = useState(category?.icon ?? null); // null = follows the name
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
    const body = { name: name.trim(), icon, type };
    void run(() => (category ? client.put(`/categories/${category.id}`, body) : client.post("/categories", body)),
      category ? "Category saved" : "Category added");
  };

  return (
    <>
      <Sheet title={category ? "Edit category" : `New ${type === "INCOME" ? "income" : "expense"} category`} onClose={onClose} footer={<>
        {category && <Button variant="danger" aria-label={`Delete ${category.name}`} onClick={() => setConfirming(true)}><Trash2 size={19} /></Button>}
        <Button type="submit" form="category-form" className="flex-1" disabled={busy}>Save</Button>
      </>}>
        <form id="category-form" onSubmit={save} className="space-y-5">
          <Field label="Name">
            <input className="input" required maxLength={50} value={name} onChange={(e) => setName(e.target.value)} />
          </Field>
          <div role="group" aria-label="Icon">
            <span className="mb-1.5 block text-sm font-medium text-muted">Icon</span>
            <div className="grid grid-cols-[repeat(auto-fill,minmax(3rem,1fr))] gap-2">
              {Object.entries(CATEGORY_ICONS).map(([key, Icon]) => {
                const selected = iconKey(name, icon) === key;
                return (
                  <button key={key} type="button" aria-label={key} aria-pressed={selected} onClick={() => setIcon(key)}
                    className={`grid h-12 place-items-center rounded-xl ${selected ? "bg-accent text-white" : "bg-accent-soft text-accent-ink"}`}><Icon size={21} /></button>
                );
              })}
            </div>
          </div>
        </form>
      </Sheet>
      {confirming && (
        <Confirm title={`Delete ${category.name}?`} action="Delete" onClose={() => setConfirming(false)}
          text="Its transactions stay, without a category. Its budget is removed."
          onConfirm={() => run(() => client.delete(`/categories/${category.id}`), "Category deleted")} />
      )}
    </>
  );
}

export default function Categories() {
  const { data, error, reload } = useLoad(fetchCategories);
  const [type, setType] = useState("EXPENSE");
  const [sheet, setSheet] = useState(null); // { category } while open
  const [adding, setAdding] = useState(false);

  const categories = data?.filter((c) => c.type === type) ?? [];
  const taken = new Set(data?.map((c) => c.name.toLowerCase()));
  const suggested = SUGGESTED[type].filter((name) => !taken.has(name.toLowerCase()));

  const add = async (name) => {
    setAdding(true);
    try {
      await client.post("/categories", { name, type });
      toast.success(`${name} added`);
      reload();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setAdding(false);
    }
  };

  return (
    <>
      <PageHeader title="Categories" back="/more">
        <Button variant="secondary" className="!min-h-11 !px-4" onClick={() => setSheet({})}><Plus size={18} /> New</Button>
      </PageHeader>
      <div className="mb-4">
        <Segmented label="Type" value={type} onChange={setType}
          options={[{ value: "EXPENSE", label: "Expenses" }, { value: "INCOME", label: "Income" }]} />
      </div>

      {error ? <ErrorState message={error} onRetry={reload} /> : !data ? <Skeleton heights={[420]} /> : (
        <div className="space-y-6">
          {categories.length === 0 ? <Empty icon={Tag} title="No categories" text="Create one, or pick from the suggestions below." /> : (
            <Card className="divide-y divide-line overflow-hidden !p-0 lg:grid lg:grid-cols-2 lg:divide-y-0">
              {categories.map((c) => (
                <button key={c.id} type="button" aria-label={`Edit ${c.name}`} onClick={() => setSheet({ category: c })}
                  className="flex w-full items-center gap-3 px-4 py-2.5 text-left active:bg-page">
                  <CategoryBadge name={c.name} icon={c.icon} />
                  <span className="min-w-0 flex-1 truncate text-[15px] font-medium">{c.name}</span>
                  <Pencil size={17} className="text-muted" aria-hidden="true" />
                </button>
              ))}
            </Card>
          )}
          {suggested.length > 0 && (
            <section>
              <h2 className="mb-2 px-1 text-sm font-semibold text-muted">Tap to add</h2>
              <div className="flex flex-wrap gap-2">
                {suggested.map((name) => (
                  <button key={name} type="button" disabled={adding} onClick={() => add(name)}
                    className="flex min-h-11 items-center gap-2 rounded-full border border-line bg-card px-3.5 text-sm font-medium disabled:opacity-50">
                    <CategoryIcon name={name} size={17} /> {name}
                  </button>
                ))}
              </div>
            </section>
          )}
        </div>
      )}

      {sheet && <CategorySheet category={sheet.category} type={type} onClose={() => setSheet(null)} onSaved={reload} />}
    </>
  );
}
