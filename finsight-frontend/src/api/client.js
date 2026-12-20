import axios from "axios";

// Same origin by default. Set VITE_API_URL at build time if the API is on another domain.
const baseURL = import.meta.env.VITE_API_URL || "/api";

const client = axios.create({ baseURL });

export function saveSession(data) {
  localStorage.setItem("token", data.token);
  localStorage.setItem("refreshToken", data.refreshToken);
  localStorage.setItem("user", JSON.stringify({ email: data.email, fullName: data.fullName }));
}

export const PUSH_CHOICE = "notifications"; // see utils/push.js

export function clearSession() {
  localStorage.removeItem("token");
  localStorage.removeItem("refreshToken");
  localStorage.removeItem("user");
  localStorage.removeItem(PUSH_CHOICE);
  // Whoever uses this device next must not see the last person's messages
  navigator.serviceWorker?.getRegistration()
    .then((registration) => registration?.pushManager?.getSubscription())
    .then((subscription) => subscription?.unsubscribe())
    .catch(() => {});
}

client.interceptors.request.use((config) => {
  const token = localStorage.getItem("token");
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

async function refreshSession() {
  const refreshToken = localStorage.getItem("refreshToken");
  try {
    const { data } = await axios.post(`${baseURL}/auth/refresh`, { refreshToken });
    saveSession(data);
  } catch (err) {
    // Refresh tokens work once. If another tab just used this one, carry on with its new session.
    const current = localStorage.getItem("refreshToken");
    if (err.response?.status === 401 && current && current !== refreshToken) return;
    throw err;
  }
}

let refreshing = null; // dedupe concurrent refreshes

client.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config;

    // Try a silent refresh exactly once per request
    if (error.response?.status !== 401 || original._retried || original.url.includes("/auth/")) {
      return Promise.reject(error);
    }
    original._retried = true;
    try {
      refreshing ??= refreshSession().finally(() => { refreshing = null; });
      await refreshing;
    } catch (refreshError) {
      // Only sign out when the server rejected the session, not when the network dropped
      if (refreshError.response?.status === 401) {
        clearSession();
        window.location.href = "/login";
      }
      return Promise.reject(refreshError);
    }
    return client(original); // the request interceptor adds the new token
  }
);

export default client;
