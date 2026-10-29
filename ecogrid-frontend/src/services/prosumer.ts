import { api } from "./api";
import type {
  Prosumer,
  Page,
  UpdateProsumerPayload,
  UpdateStatusPayload,
  CreateUserPayload,
  AuditLog,
} from "@/types";

export const prosumerService = {
  /** ADMIN/OPERATOR — platform-wide user directory. */
  async list(page = 0, size = 20): Promise<Page<Prosumer>> {
    const { data } = await api.get<Page<Prosumer>>("/api/prosumers", { params: { page, size } });
    return data;
  },

  async getById(id: string | number): Promise<Prosumer> {
    const { data } = await api.get<Prosumer>(`/api/prosumers/${id}`);
    return data;
  },

  async update(id: string | number, payload: UpdateProsumerPayload): Promise<Prosumer> {
    const { data } = await api.put<Prosumer>(`/api/prosumers/${id}`, payload);
    return data;
  },

  /** ADMIN only — activate/suspend/deactivate any account. */
  async updateStatus(id: string | number, payload: UpdateStatusPayload): Promise<Prosumer> {
    const { data } = await api.patch<Prosumer>(`/api/prosumers/${id}/status`, payload);
    return data;
  },

  /** ADMIN only — provision an account directly, including ADMIN/OPERATOR roles. */
  async create(payload: CreateUserPayload): Promise<Prosumer> {
    const { data } = await api.post<Prosumer>("/api/prosumers", payload);
    return data;
  },

  /** ADMIN only. */
  async remove(id: string | number): Promise<void> {
    await api.delete(`/api/prosumers/${id}`);
  },

  /** ADMIN only — platform audit trail (auth events + admin actions). */
  async auditLogs(page = 0, size = 50): Promise<Page<AuditLog>> {
    const { data } = await api.get<Page<AuditLog>>("/api/prosumers/admin/audit-logs", { params: { page, size } });
    return data;
  },
};
