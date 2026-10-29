import type { LucideIcon } from "lucide-react";
import { motion } from "framer-motion";
import { cn } from "@/utils/cn";

interface StatCardProps {
  label: string;
  value: string;
  icon: LucideIcon;
  trend?: { value: string; positive: boolean };
  accent?: "emerald" | "cyan" | "amber" | "graphite";
  index?: number;
}

const ACCENTS: Record<string, string> = {
  emerald: "bg-emerald-50 text-emerald-600 dark:bg-emerald-500/10 dark:text-emerald-400",
  cyan: "bg-cyan-50 text-cyan-600 dark:bg-cyan-500/10 dark:text-cyan-400",
  amber: "bg-amber-500/10 text-amber-600 dark:text-amber-400",
  graphite: "bg-graphite-100 text-graphite-600 dark:bg-graphite-800 dark:text-graphite-300",
};

export function StatCard({ label, value, icon: Icon, trend, accent = "emerald", index = 0 }: StatCardProps) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3, delay: index * 0.05 }}
      className="rounded-xl border border-graphite-200 bg-white p-5 shadow-panel dark:border-graphite-700 dark:bg-graphite-900"
    >
      <div className="flex items-center justify-between">
        <p className="text-xs font-medium text-graphite-500 dark:text-graphite-400">{label}</p>
        <div className={cn("flex h-8 w-8 items-center justify-center rounded-lg", ACCENTS[accent])}>
          <Icon className="h-4 w-4" />
        </div>
      </div>
      <p className="mt-3 text-2xl font-bold tracking-tight text-graphite-900 dark:text-white">{value}</p>
      {trend && (
        <p className={cn("mt-1.5 text-xs font-medium", trend.positive ? "text-emerald-600 dark:text-emerald-400" : "text-rose-500")}>
          {trend.positive ? "▲" : "▼"} {trend.value}
        </p>
      )}
    </motion.div>
  );
}
