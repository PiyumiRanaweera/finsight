import { createContext, useContext, useState } from "react";
import client, { clearSession, saveSession } from "../api/client";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem("user"));
    } catch {
      return null;
    }
  });

  const startSession = (data) => {
    saveSession(data);
    setUser({ email: data.email, fullName: data.fullName });
  };

  const login = async (email, password) => {
    startSession((await client.post("/auth/login", { email, password })).data);
  };

  const register = async (email, password, fullName) => {
    startSession((await client.post("/auth/register", { email, password, fullName })).data);
  };

  const updateName = (fullName) => {
    const updated = { ...user, fullName };
    localStorage.setItem("user", JSON.stringify(updated));
    setUser(updated);
  };

  const logout = async () => {
    const refreshToken = localStorage.getItem("refreshToken");
    clearSession();
    setUser(null);
    try { await client.post("/auth/logout", { refreshToken }); } catch { /* best effort */ }
  };

  return (
    <AuthContext.Provider value={{ user, login, register, logout, startSession, updateName }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
