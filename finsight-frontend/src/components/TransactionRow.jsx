import { ArrowLeftRight } from "lucide-react";
import { fmtExact } from "../utils/format";
import { Badge, CategoryBadge } from "./icons";

/** tx is a transaction, or a transfer turned into a row with transferRow(). */
export default function TransactionRow({ tx, onClick, detail }) {
  const transfer = tx.type === "TRANSFER";
  const income = tx.type === "INCOME";
  const about = transfer ? tx.note || "Transfer"
    : [tx.categoryName ?? "Uncategorized", tx.accountName].filter(Boolean).join(" · ");
  return (
    <button type="button" onClick={onClick} className="flex w-full items-center gap-3 px-4 py-3 text-left active:bg-page">
      {transfer ? <Badge icon={ArrowLeftRight} /> : <CategoryBadge name={tx.categoryName} icon={tx.categoryIcon} />}
      <span className="min-w-0 flex-1">
        <span className="block truncate text-[15px] font-medium">{tx.description}</span>
        <span className="block truncate text-sm text-muted">{detail ?? about}</span>
      </span>
      <span className={`shrink-0 text-[15px] font-semibold tabular-nums ${income ? "text-pos" : transfer ? "text-muted" : ""}`}>
        {income ? "+" : transfer ? "" : "−"}{fmtExact(tx.amount)}
      </span>
    </button>
  );
}
