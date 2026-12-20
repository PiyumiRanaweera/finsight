import { useEffect, useRef, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { SendHorizontal, Sparkles } from "lucide-react";
import client from "../api/client";
import { errorMessage } from "../api/errors";
import { PageHeader } from "../components/ui";

const EXAMPLES = ["How much did I spend this month?", "What's my biggest expense?", "Compare this month with last month"];

export default function Assistant() {
  const { messages, setMessages } = useOutletContext();
  const [input, setInput] = useState("");
  const [thinking, setThinking] = useState(false);
  const bottom = useRef(null);

  useEffect(() => {
    if (messages.length) bottom.current?.scrollIntoView({ block: "end" });
  }, [messages, thinking]);

  const ask = async (text) => {
    const question = text.trim();
    if (!question || thinking) return;
    setMessages((m) => [...m, { role: "user", content: question }]);
    setInput("");
    setThinking(true);
    try {
      // Earlier turns give context; failed answers aren't part of the conversation
      const history = messages.filter((m) => !m.failed).slice(-8).map(({ role, content }) => ({ role, content }));
      const { data } = await client.post("/ai/chat", { question, history });
      setMessages((m) => [...m, { role: "assistant", content: data.answer }]);
    } catch (err) {
      setMessages((m) => [...m, { role: "assistant", content: errorMessage(err), failed: true }]);
    } finally {
      setThinking(false);
    }
  };

  return (
    <>
      <PageHeader title="Assistant" back="/more" />

      {messages.length === 0 && (
        <div className="py-8 text-center">
          <span className="mx-auto mb-4 grid size-14 place-items-center rounded-2xl bg-accent-soft text-accent-ink"><Sparkles size={26} /></span>
          <p className="font-semibold">Ask about your money</p>
          <p className="mx-auto mt-1 max-w-xs text-sm text-muted">Answers use your last 3 months of transactions, which are sent to Google Gemini.</p>
          <div className="mx-auto mt-6 flex max-w-sm flex-col gap-2">
            {EXAMPLES.map((q) => (
              <button key={q} type="button" onClick={() => ask(q)}
                className="min-h-12 rounded-xl border border-line bg-card px-4 text-left text-[15px] font-medium active:bg-page">{q}</button>
            ))}
          </div>
        </div>
      )}

      <div aria-live="polite" className="space-y-3 pb-20">
        {messages.map((m, i) => (
          <div key={i} data-role={m.role}
            className={`w-fit max-w-[85%] whitespace-pre-line rounded-2xl px-4 py-3 text-[15px] leading-relaxed ${
              m.role === "user" ? "ml-auto rounded-br-md bg-accent text-white" : `rounded-bl-md border border-line bg-card ${m.failed ? "text-neg" : ""}`}`}>
            {m.content}
          </div>
        ))}
        {thinking && <p className="w-fit rounded-2xl border border-line bg-card px-4 py-3 text-[15px] text-muted">Thinking…</p>}
        <div ref={bottom} className="scroll-mb-44" />
      </div>

      <form onSubmit={(e) => { e.preventDefault(); void ask(input); }}
        className="fixed inset-x-0 bottom-[calc(env(safe-area-inset-bottom)+4rem)] z-20 border-t border-line bg-page px-4 py-3 lg:bottom-0 lg:left-64 lg:px-10">
        <div className="mx-auto flex max-w-xl gap-2 lg:max-w-5xl">
          <input className="input" aria-label="Your question" placeholder="Ask a question" maxLength={1000} enterKeyHint="send"
            value={input} onChange={(e) => setInput(e.target.value)} />
          <button type="submit" aria-label="Send" disabled={thinking || !input.trim()}
            className="grid size-12 shrink-0 place-items-center rounded-xl bg-accent text-white disabled:opacity-50"><SendHorizontal size={20} /></button>
        </div>
      </form>
    </>
  );
}
