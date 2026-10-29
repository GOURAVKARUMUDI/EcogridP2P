import { api } from "./api";
import type { AuthResponse, LoginPayload, RegisterPayload, Prosumer } from "@/types";

export const authService = {
  async register(payload: RegisterPayload): Promise<Prosumer> {
    const { data } = await api.post<Prosumer>("/api/auth/register", payload);
    return data;
  },

  async login(payload: LoginPayload): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>("/api/auth/login", payload);
    return data;
  },
};
