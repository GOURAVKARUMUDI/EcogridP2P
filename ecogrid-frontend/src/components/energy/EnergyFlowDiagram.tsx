import { motion } from "framer-motion";
import { Sun, Home, TrendingUp, Store, Users, type LucideIcon } from "lucide-react";
import { cn } from "@/utils/cn";
import { formatEnergy } from "@/utils/format";

interface FlowStage {
  label: string;
  sublabel?: string;
  value: number;
  icon: LucideIcon;
  accent: "emerald" | "cyan" | "amber" | "graphite";
}

const ACCENT_CLASSES: Record<FlowStage["accent"], string> = {
  emerald: "border-emerald-500/30 bg-emerald-500/10 text-emerald-600 dark:text-emerald-400",
  cyan: "border-cyan-500/30 bg-cyan-500/10 text-cyan-600 dark:text-cyan-400",
  amber: "border-amber-500/30 bg-amber-500/10 text-amber-600 dark:text-amber-400",
  graphite: "border-graphite-300 bg-graphite-100 text-graphite-600 dark:border-graphite-600 dark:bg-graphite-800 dark:text-graphite-300",
};

/**
 * The energy-flow visualization required across the Prosumer ("My Energy")
 * and Operator ("Energy Flow") consoles: SOLAR -> HOME/BUSINESS -> SURPLUS ->
 * ECOGRID MARKET -> BUYER. `personal` scopes it to one prosumer's numbers;
 * the Operator page instead passes platform-wide aggregates.
 */
export function EnergyFlowDiagram({
  generated,
  consumed,
  surplus,
  traded,
  personal = true,
}: {
  generated: number;
  consumed: number;
  surplus: number;
  traded: number;
  personal?: boolean;
}) {
  const stages: FlowStage[] = [
    { label: "SOLAR", sublabel: "Generated", value: generated, icon: Sun, accent: "amber" },
    { label: personal ? "HOME / BUSINESS" : "GRID DEMAND", sublabel: "Consumed", value: consumed, icon: Home, accent: "cyan" },
    { label: "SURPLUS", sublabel: "Exported", value: Math.max(surplus, 0), icon: TrendingUp, accent: "emerald" },
    { label: "ECOGRID MARKET", sublabel: "Cleared", value: traded, icon: Store, accent: "emerald" },
    { label: personal ? "BUYER" : "BUYERS", sublabel: "Delivered", value: traded, icon: Users, accent: "graphite" },
  ];

  return (
    <div className="flex flex-col gap-2 overflow-x-auto pb-2 sm:flex-row sm:items-center sm:gap-0">
      {stages.map((stage, i) => (
        <div key={stage.label} className="flex flex-1 items-center">
          <motion.div
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.3, delay: i * 0.08 }}
            className={cn("flex min-w-[128px] flex-1 flex-col items-center gap-2 rounded-xl border p-4 text-center", ACCENT_CLASSES[stage.accent])}
          >
            <stage.icon className="h-5 w-5" />
            <div>
              <p className="text-[10px] font-bold uppercase tracking-wider opacity-80">{stage.label}</p>
              <p className="mt-0.5 text-sm font-bold">{formatEnergy(stage.value)}</p>
              {stage.sublabel && <p className="text-[10px] opacity-70">{stage.sublabel}</p>}
            </div>
          </motion.div>
          {i < stages.length - 1 && (
            <div className="hidden shrink-0 px-1 sm:block">
              <motion.div
                initial={{ scaleX: 0 }}
                animate={{ scaleX: 1 }}
                transition={{ duration: 0.3, delay: i * 0.08 + 0.15 }}
                style={{ originX: 0 }}
                className="h-0.5 w-6 rounded-full bg-emerald-400/60"
              />
            </div>
          )}
        </div>
      ))}
    </div>
  );
}
