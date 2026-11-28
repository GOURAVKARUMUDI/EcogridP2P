import { api } from "./api";
import type { Page, Wallet, WalletTransaction } from "@/types";

/** Simulated wallet — balances are demo money; no real payment is taken. */
export const walletService = {
  async balance(): Promise<Wallet> {
    const { data } = await api.get<Wallet>("/api/wallet/balance");
    return data;
  },

  async transactions(page = 0, size = 20): Promise<Page<WalletTransaction>> {
    const { data } = await api.get<Page<WalletTransaction>>("/api/wallet/transactions", { params: { page, size } });
    return data;
  },

  /** PROSUMER/BUYER only — adds simulated funds to the caller's own wallet. */
  async deposit(amount: number): Promise<Wallet> {
    const { data } = await api.post<Wallet>("/api/wallet/deposit", { amount });
    return data;
  },
};
