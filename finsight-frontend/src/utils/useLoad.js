import { useEffect, useState } from "react";
import { errorMessage } from "../api/errors";

/**
 * Runs fetcher now and whenever it or version changes. The fetcher must be stable
 * (module-level or useCallback). reload() and version keep the old data on screen meanwhile.
 */
export function useLoad(fetcher, version = 0) {
  const [state, setState] = useState({ fetcher: null });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let current = true; // ignore answers the user has already moved on from
    fetcher().then(
      (data) => { if (current) setState({ fetcher, data }); },
      (err) => { if (current) setState({ fetcher, error: errorMessage(err) }); },
    );
    return () => { current = false; };
  }, [fetcher, version, attempt]);

  const fresh = state.fetcher === fetcher ? state : {};
  return { data: fresh.data, error: fresh.error, reload: () => setAttempt((n) => n + 1) };
}
