import { ChevronLeft, ChevronRight } from "lucide-react";
import { IconButton } from "./ui";

export const thisMonth = () => {
  const now = new Date();
  return { year: now.getFullYear(), month: now.getMonth() + 1 };
};

/** Steps through months, or through years with yearly. */
export default function MonthStepper({ value, onChange, yearly = false, className = "" }) {
  const unit = yearly ? "year" : "month";
  const step = (by) => {
    const d = new Date(value.year + (yearly ? by : 0), value.month - 1 + (yearly ? 0 : by), 1);
    onChange({ year: d.getFullYear(), month: d.getMonth() + 1 });
  };
  const label = yearly ? value.year : new Date(value.year, value.month - 1, 1)
    .toLocaleDateString("en-GB", { month: "long", year: "numeric" });

  return (
    <div className={`flex items-center justify-between rounded-xl border border-line bg-card ${className}`}>
      <IconButton label={`Previous ${unit}`} onClick={() => step(-1)}><ChevronLeft size={20} /></IconButton>
      <span aria-live="polite" className="text-center text-[15px] font-semibold">{label}</span>
      <IconButton label={`Next ${unit}`} onClick={() => step(1)}><ChevronRight size={20} /></IconButton>
    </div>
  );
}
