import { useEffect } from "react";
import { Link, useOutletContext } from "react-router-dom";
import { Bell, CalendarClock, ChartPie, PencilLine, Settings } from "lucide-react";
import client from "../api/client";
import ErrorState from "../components/ErrorState";
import { Badge } from "../components/icons";
import { Card, Empty, PageHeader, Skeleton } from "../components/ui";
import { friendlyDate, todayISO } from "../utils/format";
import { useLoad } from "../utils/useLoad";

const ICONS = { BILL: CalendarClock, BUDGET: ChartPie, DAILY: PencilLine };
const fetchAll = async () => (await client.get("/notifications")).data;

const when = (iso) => {
  const date = new Date(iso);
  return `${friendlyDate(todayISO(date))}, ${date.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" })}`;
};

export default function Notifications() {
  const { markRead } = useOutletContext();
  const { data, error, reload } = useLoad(fetchAll);

  useEffect(() => {
    // The new ones stay highlighted until the page is opened again
    if (data?.some((n) => !n.read)) client.post("/notifications/read").then(markRead, () => {});
  }, [data, markRead]);

  return (
    <>
      <PageHeader title="Notifications" back="/">
        <Link to="/settings" aria-label="Notification settings" className="grid size-11 place-items-center rounded-full text-muted"><Settings size={21} /></Link>
      </PageHeader>
      {error ? <ErrorState message={error} onRetry={reload} /> : !data ? <Skeleton heights={[76, 76, 76]} />
        : data.length === 0 ? <Empty icon={Bell} title="Nothing new" text="Bill reminders and budget alerts will appear here." />
        : (
          <Card className="divide-y divide-line overflow-hidden !p-0">
            {data.map((n) => (
              <Link key={n.id} to={n.link} className={`flex gap-3 px-4 py-3.5 active:bg-page ${n.read ? "" : "bg-accent-soft/50"}`}>
                <Badge icon={ICONS[n.type] ?? Bell} />
                <span className="min-w-0 flex-1">
                  <span className="block break-words text-[15px] font-medium">{n.title}</span>
                  <span className="block break-words text-sm text-muted">{n.body}</span>
                  <span className="mt-1 block text-xs text-muted">{when(n.createdAt)}</span>
                </span>
                {!n.read && <span className="mt-1.5 size-2.5 shrink-0 rounded-full bg-accent"><span className="sr-only">New</span></span>}
              </Link>
            ))}
          </Card>
        )}
    </>
  );
}
