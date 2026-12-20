import { Link } from "react-router-dom";
import { ChevronRight, LogOut, Settings, Sparkles, Tag, Wallet } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { Button, Card, PageHeader } from "../components/ui";
import { initials } from "../utils/format";

const LINKS = [
  { path: "/accounts", label: "Accounts", text: "Net worth, cards, loans and transfers", icon: Wallet },
  { path: "/assistant", label: "Assistant", text: "Ask about your spending", icon: Sparkles },
  { path: "/categories", label: "Categories", text: "Organize your transactions", icon: Tag },
  { path: "/settings", label: "Settings", text: "Appearance, install, privacy", icon: Settings },
];

export default function More() {
  const { user, logout } = useAuth();
  return (
    <>
      <PageHeader title="More" />
      <Link to="/profile" className="mb-4 flex items-center gap-4 rounded-2xl border border-line bg-card p-4 active:bg-page">
        <span className="grid size-13 shrink-0 place-items-center rounded-full bg-hero font-semibold text-white">{initials(user?.fullName)}</span>
        <span className="min-w-0 flex-1">
          <span className="block truncate font-semibold">{user?.fullName}</span>
          <span className="block truncate text-sm text-muted">{user?.email}</span>
        </span>
        <ChevronRight size={20} className="text-muted" />
      </Link>
      <Card className="mb-4 divide-y divide-line overflow-hidden !p-0">
        {LINKS.map(({ path, label, text, icon: Icon }) => (
          <Link key={path} to={path} className="flex items-center gap-3 p-4 active:bg-page">
            <span className="grid size-11 place-items-center rounded-xl bg-accent-soft text-accent-ink"><Icon size={20} /></span>
            <span className="flex-1">
              <span className="block text-[15px] font-medium">{label}</span>
              <span className="block text-sm text-muted">{text}</span>
            </span>
            <ChevronRight size={20} className="text-muted" />
          </Link>
        ))}
      </Card>
      <Button variant="danger" className="w-full" onClick={logout}><LogOut size={18} /> Log out</Button>
    </>
  );
}
