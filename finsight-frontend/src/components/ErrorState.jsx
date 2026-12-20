import { CloudOff } from "lucide-react";
import { Button, Empty } from "./ui";

export default function ErrorState({ message, onRetry }) {
  return (
    <div role="alert">
      <Empty icon={CloudOff} title="This didn't load" text={message}>
        <Button onClick={onRetry}>Try again</Button>
      </Empty>
    </div>
  );
}
