import { useState } from "react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import { isIOS, isInstalled } from "../utils/install";
import { blocked, disable, enable, isOn, supported } from "../utils/push";
import toast from "../utils/toast";
import { useLoad } from "../utils/useLoad";
import { Card, Switch } from "./ui";

const TYPES = [
  { key: "bills", label: "Bill reminders", text: "The day before a recurring payment" },
  { key: "budgets", label: "Budget alerts", text: "At 80%, and when you go over" },
  { key: "daily", label: "Daily reminder", text: "At 8 pm, if you recorded nothing that day" },
];
const fetchSettings = async () => (await client.get("/notifications/settings")).data;

export default function NotificationSettings() {
  const { data, error, reload } = useLoad(fetchSettings);
  const [device, setDevice] = useState(isOn);
  const [busy, setBusy] = useState(false);

  const run = async (action) => {
    setBusy(true);
    try {
      await action();
    } catch (err) {
      toast.error(errorMessage(err, "Couldn't change notifications"));
    } finally {
      setDevice(isOn());
      setBusy(false);
    }
  };

  let about = "Shown even when FinSight is closed";
  if (!supported()) {
    about = isIOS() && !isInstalled() ? "On an iPhone, add FinSight to your home screen first" : "This browser doesn't support notifications";
  } else if (blocked()) {
    about = "Blocked. Allow notifications for this site in your browser's settings, then reload.";
  }

  return (
    <Card>
      <h2 className="mb-2 font-semibold">Notifications</h2>
      <div className="divide-y divide-line">
        <Switch label="On this device" text={about} on={device} disabled={busy || !supported() || blocked()}
          onToggle={() => run(() => (device ? disable() : enable()))} />
        {error && <p className="py-3 text-sm text-neg">{error}</p>}
        {data && TYPES.map(({ key, label, text }) => (
          <Switch key={key} label={label} text={text} on={data[key]} disabled={busy}
            onToggle={() => run(async () => {
              await client.put("/notifications/settings", { ...data, [key]: !data[key] });
              reload();
            })} />
        ))}
      </div>
    </Card>
  );
}
