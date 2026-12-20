import { useCallback, useEffect, useState } from "react";
import { Link, Outlet, useLocation, useSearchParams } from "react-router-dom";
import { Bell, CalendarDays, ChartColumn, ChartPie, House, Menu, Plus, ReceiptText, Repeat, Settings, Sparkles, Tag, Target, Wallet } from "lucide-react";
import client from "../api/client";
import { useAuth } from "../context/AuthContext";
import { sync } from "../utils/push";
import { initials } from "../utils/format";
import ErrorBoundary from "./ErrorBoundary";
import { Logo } from "./icons";
import { thisMonth } from "./MonthStepper";
import NotificationPrompt from "./NotificationPrompt";
import TransactionSheet from "./TransactionSheet";
import { Button } from "./ui";

const SIDEBAR = [
  { path: "/", label: "Home", icon: House },
  { path: "/transactions", label: "Activity", icon: ReceiptText },
  { path: "/calendar", label: "Calendar", icon: CalendarDays },
  { path: "/charts", label: "Charts", icon: ChartColumn },
  { path: "/budgets", label: "Budgets", icon: ChartPie },
  { path: "/goals", label: "Goals", icon: Target },
  { path: "/recurring", label: "Recurring", icon: Repeat },
  { path: "/accounts", label: "Accounts", icon: Wallet },
  { path: "/categories", label: "Categories", icon: Tag },
  { path: "/assistant", label: "Assistant", icon: Sparkles },
  { path: "/notifications", label: "Notifications", icon: Bell },
  { path: "/settings", label: "Settings", icon: Settings },
];

const TABS = [
  { path: "/", label: "Home", icon: House, covers: ["/", "/notifications"] },
  { path: "/transactions", label: "Activity", icon: ReceiptText, covers: ["/transactions", "/calendar", "/charts"] },
  null, // the Add button
  { path: "/budgets", label: "Plan", icon: ChartPie, covers: ["/budgets", "/goals", "/recurring"] },
  { path: "/more", label: "More", icon: Menu, covers: ["/more", "/accounts", "/categories", "/assistant", "/profile", "/settings"] },
];

export default function Layout() {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const [params, setParams] = useSearchParams();
  const [sheet, setSheet] = useState(null); // null = closed, or what TransactionSheet starts with: {} = new
  const [unread, setUnread] = useState(0);
  const [version, setVersion] = useState(0); // goes up whenever transactions change, so pages reload
  const [period, setPeriod] = useState(thisMonth); // shared, so the chosen month follows you between pages
  const [messages, setMessages] = useState([]); // kept here so the chat survives switching tabs

  useEffect(() => {
    // ?add=1 comes from the home screen shortcut and the daily reminder
    if (!params.has("add")) return;
    setSheet({});
    setParams({}, { replace: true });
  }, [params, setParams]);

  const countUnread = useCallback(() => {
    client.get("/notifications/unread").then(({ data }) => setUnread(data.count), () => { /* only a badge */ });
  }, []);
  const markRead = useCallback(() => setUnread(0), []);

  useEffect(countUnread, [countUnread, pathname]);

  useEffect(() => {
    // A budget alert is written just after the transaction is saved
    if (version === 0) return;
    const timer = setTimeout(countUnread, 1500);
    return () => clearTimeout(timer);
  }, [countUnread, version]);

  useEffect(() => {
    void sync();
    const worker = navigator.serviceWorker;
    worker?.addEventListener("message", countUnread);
    return () => worker?.removeEventListener("message", countUnread);
  }, [countUnread]);

  useEffect(() => {
    // Braces matter: newer browsers return a promise here, which React would call as a cleanup
    window.scrollTo(0, 0);
  }, [pathname]);

  const context = {
    version,
    changed: () => setVersion((v) => v + 1),
    openTransaction: (tx = {}) => setSheet(tx),
    period,
    setPeriod,
    messages,
    setMessages,
    unread,
    markRead,
  };

  return (
    <div className="min-h-dvh lg:flex">
      <aside className="sticky top-0 hidden h-dvh w-64 shrink-0 flex-col border-r border-line bg-card p-5 lg:flex">
        <div className="mb-7 flex items-center gap-3 px-2">
          <Logo size={34} />
          <span className="text-lg font-bold tracking-tight">FinSight</span>
        </div>
        <Button className="mb-5" onClick={() => setSheet({})}><Plus size={19} /> Add transaction</Button>
        <nav aria-label="Main" className="flex-1 space-y-1 overflow-y-auto">
          {SIDEBAR.map(({ path, label, icon: Icon }) => (
            <Link key={path} to={path} aria-current={pathname === path ? "page" : undefined}
              className={`flex min-h-11 items-center gap-3 rounded-xl px-3 text-[15px] font-medium ${
                pathname === path ? "bg-accent-soft text-accent-ink" : "text-muted hover:text-ink"}`}>
              <Icon size={20} /> {label}
              {path === "/notifications" && unread > 0 && <span className="ml-auto rounded-full bg-accent px-2 text-xs leading-5 font-semibold text-white">{unread}</span>}
            </Link>
          ))}
        </nav>
        <Link to="/profile" className="flex items-center gap-3 border-t border-line px-2 pt-4">
          <span className="grid size-10 place-items-center rounded-full bg-hero text-sm font-semibold text-white">{initials(user?.fullName)}</span>
          <span className="min-w-0">
            <span className="block truncate text-sm font-semibold">{user?.fullName}</span>
            <span className="block text-xs text-muted">Profile</span>
          </span>
        </Link>
      </aside>

      <main className="mx-auto w-full min-w-0 max-w-xl px-4 pt-[calc(env(safe-area-inset-top)+1rem)] pb-[calc(env(safe-area-inset-bottom)+6.5rem)] lg:max-w-5xl lg:px-10 lg:py-9">
        {/* Keyed by page, so moving to another page clears an error */}
        <ErrorBoundary key={pathname}>
          <Outlet context={context} />
        </ErrorBoundary>
      </main>

      <nav aria-label="Main" className="fixed inset-x-0 bottom-0 z-30 border-t border-line bg-card pb-[env(safe-area-inset-bottom)] lg:hidden">
        <div className="mx-auto grid h-16 max-w-xl grid-cols-5 items-center">
          {TABS.map((tab) => {
            if (!tab) {
              return (
                <button key="add" type="button" aria-label="Add transaction" onClick={() => setSheet({})}
                  className="mx-auto grid size-13 place-items-center rounded-2xl bg-accent text-white transition active:scale-95">
                  <Plus size={26} />
                </button>
              );
            }
            const active = tab.covers.includes(pathname);
            return (
              <Link key={tab.path} to={tab.path} aria-current={active ? "page" : undefined}
                className={`flex h-full flex-col items-center justify-center gap-1 text-xs font-medium ${active ? "text-accent-ink" : "text-muted"}`}>
                <tab.icon size={22} strokeWidth={active ? 2.4 : 1.9} /> {tab.label}
              </Link>
            );
          })}
        </div>
      </nav>

      {!sheet && <NotificationPrompt />}
      {sheet && <TransactionSheet tx={sheet} onClose={() => setSheet(null)} onSaved={context.changed} />}
    </div>
  );
}
