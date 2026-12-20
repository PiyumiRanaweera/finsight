import { useSyncExternalStore } from "react";
import { Download } from "lucide-react";
import { useTheme } from "../context/ThemeContext";
import NotificationSettings from "../components/NotificationSettings";
import { Button, Card, PageHeader, Switch } from "../components/ui";
import { getInstallPrompt, install, isInstalled, isIOS, subscribe } from "../utils/install";

function InstallCard() {
  const prompt = useSyncExternalStore(subscribe, getInstallPrompt);
  if (isInstalled()) return null;
  return (
    <Card>
      <h2 className="font-semibold">Install the app</h2>
      {prompt ? (
        <>
          <p className="mt-1 mb-4 text-sm text-muted">Opens full screen from your home screen, like any other app.</p>
          <Button className="w-full" onClick={install}><Download size={18} /> Install FinSight</Button>
        </>
      ) : (
        <p className="mt-1 text-sm text-muted">
          {isIOS()
            ? "In Safari, tap the Share button, then Add to Home Screen."
            : "Open your browser's menu and choose Install app or Add to Home screen."}
        </p>
      )}
    </Card>
  );
}

export default function Settings() {
  const { dark, toggle } = useTheme();
  return (
    <div className="max-w-2xl">
      <PageHeader title="Settings" back="/more" />
      <div className="space-y-4">
        <Card className="!py-3"><Switch label="Dark mode" on={dark} onToggle={toggle} /></Card>
        <NotificationSettings />
        <InstallCard />
        <Card>
          <h2 className="font-semibold">Privacy and AI</h2>
          <p className="mt-1 text-sm leading-relaxed text-muted">
            AI features send data to Google Gemini only when you use them: the assistant and insights send your
            transactions, category suggestions and CSV import send descriptions, and receipt scanning
            sends the photo. Everything else works without AI.
          </p>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            Notifications are encrypted, so your browser's push service can't read them. They can show amounts on your lock screen.
          </p>
        </Card>
        <p className="px-1 text-sm text-muted">FinSight, by Piyumi Ranaweera</p>
      </div>
    </div>
  );
}
