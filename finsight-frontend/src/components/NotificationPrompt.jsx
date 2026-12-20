import { useState } from "react";
import { BellRing } from "lucide-react";
import { errorMessage } from "../api/errors";
import { decline, enable, shouldAsk } from "../utils/push";
import toast from "../utils/toast";
import { Button, Sheet } from "./ui";

/** Asks once after signing in. The browser's own question follows only after a yes, because a no there is final. */
export default function NotificationPrompt() {
  const [open, setOpen] = useState(shouldAsk);
  const [busy, setBusy] = useState(false);
  if (!open) return null;

  const no = () => {
    decline();
    setOpen(false);
  };
  const yes = async () => {
    setBusy(true);
    try {
      if (!(await enable())) toast.info("You can turn them on later in Settings");
    } catch (err) {
      toast.error(errorMessage(err, "Couldn't turn on notifications. Try again in Settings."));
    }
    setOpen(false);
  };

  return (
    <Sheet title="Turn on notifications?" onClose={no} footer={<>
      <Button variant="outline" className="flex-1" onClick={no} disabled={busy}>Not now</Button>
      <Button className="flex-1" onClick={yes} disabled={busy}>{busy ? "Turning on…" : "Turn on"}</Button>
    </>}>
      <div className="flex gap-4">
        <span className="grid size-12 shrink-0 place-items-center rounded-2xl bg-accent-soft text-accent-ink"><BellRing size={24} /></span>
        <p className="text-[15px] text-muted">
          We'll tell you the day before a bill is due, and when a budget is nearly used up. You can change this in Settings.
        </p>
      </div>
    </Sheet>
  );
}
