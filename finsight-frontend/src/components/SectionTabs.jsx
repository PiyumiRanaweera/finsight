import { useLocation, useNavigate } from "react-router-dom";
import { Segmented } from "./ui";

const SECTIONS = {
  activity: [{ value: "/transactions", label: "List" }, { value: "/calendar", label: "Calendar" }, { value: "/charts", label: "Charts" }],
  plan: [{ value: "/budgets", label: "Budgets" }, { value: "/goals", label: "Goals" }, { value: "/recurring", label: "Recurring" }],
};

/** On phones, related pages share one tab of the tab bar. The desktop sidebar lists them all. */
export default function SectionTabs({ section }) {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  return (
    <div className="mb-4 lg:hidden">
      <Segmented label="View" value={pathname} options={SECTIONS[section]}
        onChange={(path) => navigate(path, { replace: true })} />
    </div>
  );
}
