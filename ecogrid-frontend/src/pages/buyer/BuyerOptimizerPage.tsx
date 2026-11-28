import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { motion } from "framer-motion";
import {
  Sparkles,
  Zap,
  IndianRupee,
  Layers,
  CheckCircle2,
  AlertTriangle,
  Info,
  ShoppingCart,
  RefreshCw,
} from "lucide-react";
import { toast } from "sonner";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Select } from "@/components/ui/Select";
import { StatCard } from "@/components/dashboard/StatCard";
import { EmptyState } from "@/components/ui/EmptyState";
import { useAuth } from "@/context/AuthContext";
import { matchingService } from "@/services/matching";
import { formatEnergy, formatCurrency, formatPricePerUnit, formatDateTime } from "@/utils/format";
import type { EnergyRecommendationResponse, RecommendationStrategy } from "@/types";
import type { NormalizedApiError } from "@/services/api";

const STRATEGY_DESCRIPTIONS: Record<RecommendationStrategy, string> = {
  LOWEST_COST: "Minimizes total INR spend by filling from the cheapest eligible sellers first.",
  BEST_AVAILABILITY: "Minimizes seller fragmentation by preferring single-offer fills or largest supply.",
  BALANCED: "Deterministic weighted score combining unit price competitiveness (60%) and supply adequacy (40%).",
};

export default function BuyerOptimizerPage() {
  const { prosumer } = useAuth();
  const buyerId = prosumer?.prosumerId ?? "";
  const isProsumer = prosumer?.role === "PROSUMER";
  const navigate = useNavigate();

  const [energyAmount, setEnergyAmount] = useState("20");
  const [maxPricePerUnit, setMaxPricePerUnit] = useState("");
  const [maxTotalBudget, setMaxTotalBudget] = useState("");
  const [strategy, setStrategy] = useState<RecommendationStrategy>("LOWEST_COST");

  const [errors, setErrors] = useState<{
    energyAmount?: string;
    maxPricePerUnit?: string;
    maxTotalBudget?: string;
    form?: string;
  }>({});
  const [loading, setLoading] = useState(false);
  const [executing, setExecuting] = useState(false);
  const [result, setResult] = useState<EnergyRecommendationResponse | null>(null);
  const [executionKey, setExecutionKey] = useState<string>(() => crypto.randomUUID());

  function validate(): boolean {
    const next: typeof errors = {};
    const energy = Number(energyAmount);
    if (!energyAmount.trim() || Number.isNaN(energy) || energy <= 0) {
      next.energyAmount = "Enter a positive energy requirement in kWh";
    } else if (energy > 1_000_000) {
      next.energyAmount = "Energy requirement cannot exceed 1,000,000 kWh";
    }

    if (maxPricePerUnit.trim()) {
      const maxP = Number(maxPricePerUnit);
      if (Number.isNaN(maxP) || maxP <= 0) {
        next.maxPricePerUnit = "Max price per kWh must be a positive number";
      }
    }

    if (maxTotalBudget.trim()) {
      const budget = Number(maxTotalBudget);
      if (Number.isNaN(budget) || budget < 0.01) {
        next.maxTotalBudget = "Total budget must be at least ₹0.01";
      }
    }

    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleRecommend(e?: FormEvent) {
    if (e) e.preventDefault();
    if (!validate()) return;
    setLoading(true);
    setErrors({});
    try {
      const response = await matchingService.recommendEnergy({
        buyerId,
        energyAmount: Number(energyAmount),
        maxPricePerUnit: maxPricePerUnit.trim() ? Number(maxPricePerUnit) : undefined,
        maxTotalBudget: maxTotalBudget.trim() ? Number(maxTotalBudget) : undefined,
        strategy,
      });
      setResult(response);
      setExecutionKey(crypto.randomUUID());
      if (response.allocations.length === 0) {
        toast.warning("No eligible open listings matched your criteria.");
      } else {
        toast.success(`Optimized plan ready across ${response.allocations.length} offer(s).`);
      }
    } catch (err) {
      const apiErr = err as NormalizedApiError;
      setErrors({ form: apiErr.message || "Unable to compute energy recommendation" });
      toast.error(apiErr.message || "Recommendation failed");
    } finally {
      setLoading(false);
    }
  }

  async function handleExecutePlan() {
    if (!result || result.allocations.length === 0) return;
    setExecuting(true);
    setErrors({});
    try {
      const exec = await matchingService.executeRecommendation(
        {
          buyerId,
          maxTotalBudget: maxTotalBudget.trim() ? Number(maxTotalBudget) : undefined,
          items: result.allocations.map((a) => ({
            listingId: a.listingId,
            energyAmount: a.allocatedEnergy,
            expectedPricePerUnit: a.pricePerUnit,
          })),
        },
        executionKey,
      );
      toast.success(
        `Matched ${exec.executionCount} trade(s) for ${formatEnergy(exec.totalMatchedEnergy)} (${formatCurrency(exec.totalEstimatedCost)})`,
      );
      navigate(isProsumer ? "/prosumer/trades" : "/buyer/trades");
    } catch (err) {
      const apiErr = err as NormalizedApiError;
      const msg = apiErr.message || "Failed to execute recommended plan";
      setErrors({ form: msg });
      toast.error(msg);
      if (apiErr.status === 409) {
        // Stale quote: refresh key for next recommendation attempt
        setExecutionKey(crypto.randomUUID());
      }
    } finally {
      setExecuting(false);
    }
  }

  return (
    <RoleShell title="Smart Energy Optimizer">
      <div className="mb-6 flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="flex items-center gap-2 text-lg font-semibold text-graphite-900 dark:text-white">
            <Sparkles className="h-5 w-5 text-emerald-500" />
            EcoGrid Smart Energy Optimizer
          </h2>
          <p className="text-xs text-graphite-500 dark:text-graphite-400">
            Compute explainable, multi-seller renewable energy purchase plans tailored to your cost, availability, and budget constraints.
          </p>
        </div>
      </div>

      <Card>
        <CardContent>
          <form onSubmit={handleRecommend} noValidate className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-4">
            <div>
              <Label htmlFor="optimizer-energy">Required energy (kWh)</Label>
              <Input
                id="optimizer-energy"
                type="number"
                step="0.001"
                min="0.001"
                value={energyAmount}
                onChange={(e) => setEnergyAmount(e.target.value)}
                error={errors.energyAmount}
                placeholder="e.g. 20"
              />
              <FieldError>{errors.energyAmount}</FieldError>
            </div>

            <div>
              <Label htmlFor="optimizer-max-price">Max price / kWh (INR, optional)</Label>
              <Input
                id="optimizer-max-price"
                type="number"
                step="0.01"
                min="0.01"
                value={maxPricePerUnit}
                onChange={(e) => setMaxPricePerUnit(e.target.value)}
                error={errors.maxPricePerUnit}
                placeholder="No ceiling"
              />
              <FieldError>{errors.maxPricePerUnit}</FieldError>
            </div>

            <div>
              <Label htmlFor="optimizer-budget">Max total budget (INR, optional)</Label>
              <Input
                id="optimizer-budget"
                type="number"
                step="0.01"
                min="0.01"
                value={maxTotalBudget}
                onChange={(e) => setMaxTotalBudget(e.target.value)}
                error={errors.maxTotalBudget}
                placeholder="No budget cap"
              />
              <FieldError>{errors.maxTotalBudget}</FieldError>
            </div>

            <div>
              <Label htmlFor="optimizer-strategy">Optimization strategy</Label>
              <Select
                id="optimizer-strategy"
                value={strategy}
                onChange={(e) => setStrategy(e.target.value as RecommendationStrategy)}
              >
                <option value="LOWEST_COST">Lowest Cost</option>
                <option value="BEST_AVAILABILITY">Best Availability</option>
                <option value="BALANCED">Balanced (60% Price / 40% Supply)</option>
              </Select>
              <p className="mt-1 text-[11px] text-graphite-500 dark:text-graphite-400">
                {STRATEGY_DESCRIPTIONS[strategy]}
              </p>
            </div>

            {errors.form && (
              <div className="md:col-span-2 lg:col-span-4 rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2.5 text-sm text-rose-600 dark:text-rose-400">
                {errors.form}
              </div>
            )}

            <div className="md:col-span-2 lg:col-span-4 flex flex-wrap items-center gap-3">
              <Button type="submit" loading={loading}>
                <Sparkles className="h-4 w-4" />
                Generate recommendation
              </Button>
              {result && (
                <Button type="button" variant="secondary" onClick={() => handleRecommend()} loading={loading}>
                  <RefreshCw className="h-4 w-4" />
                  Refresh quote
                </Button>
              )}
            </div>
          </form>
        </CardContent>
      </Card>

      {result && (
        <motion.div
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.25 }}
          className="mt-6 space-y-6"
        >
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard
              label="Recommended energy"
              value={`${formatEnergy(result.recommendedEnergy)} (${result.fulfillmentPercentage.toFixed(1)}%)`}
              icon={Zap}
              accent="emerald"
              index={0}
            />
            <StatCard
              label="Estimated total cost"
              value={formatCurrency(result.estimatedTotalCost)}
              icon={IndianRupee}
              accent="amber"
              index={1}
            />
            <StatCard
              label="Weighted avg price"
              value={result.recommendedEnergy > 0 ? formatPricePerUnit(result.weightedAveragePrice) : "—"}
              icon={CheckCircle2}
              accent="cyan"
              index={2}
            />
            <StatCard
              label="Selected offers"
              value={String(result.allocations.length)}
              icon={Layers}
              accent="graphite"
              index={3}
            />
          </div>

          {result.warnings.length > 0 && (
            <div className="rounded-xl border border-amber-500/30 bg-amber-500/10 p-4 text-sm text-amber-800 dark:text-amber-300">
              <div className="mb-1.5 flex items-center gap-2 font-semibold">
                <AlertTriangle className="h-4 w-4" />
                Notices &amp; Warnings
              </div>
              <ul className="list-disc space-y-1 pl-5 text-xs">
                {result.warnings.map((w, idx) => (
                  <li key={idx}>{w}</li>
                ))}
              </ul>
            </div>
          )}

          <Card>
            <CardContent className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="flex items-center gap-2 text-sm font-semibold text-graphite-900 dark:text-white">
                  <Info className="h-4 w-4 text-emerald-500" />
                  Why this plan was recommended
                </h3>
                <span className="text-[11px] text-graphite-400">
                  Quote generated {formatDateTime(result.generatedAt)} · Strategy: {result.strategy}
                </span>
              </div>
              <ul className="list-disc space-y-1 pl-5 text-xs text-graphite-600 dark:text-graphite-300">
                {result.explanations.map((line, idx) => (
                  <li key={idx}>{line}</li>
                ))}
              </ul>
            </CardContent>
          </Card>

          {result.allocations.length === 0 ? (
            <Card>
              <EmptyState
                icon={Sparkles}
                title="No offers matched your criteria"
                description="Try increasing your max price per kWh, raising your budget cap, or lowering the requested kWh."
              />
            </Card>
          ) : (
            <Card>
              <CardContent className="space-y-4">
                <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <h3 className="text-base font-semibold text-graphite-900 dark:text-white">
                      Recommended Multi-Seller Allocation
                    </h3>
                    <p className="text-xs text-graphite-500 dark:text-graphite-400">
                      Executing this plan locks and validates all {result.allocations.length} listing(s) atomically before creating trades.
                    </p>
                  </div>
                  <Button onClick={handleExecutePlan} loading={executing}>
                    <ShoppingCart className="h-4 w-4" />
                    Execute recommended plan ({formatCurrency(result.estimatedTotalCost)})
                  </Button>
                </div>

                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-graphite-200 text-xs text-graphite-500 dark:border-graphite-800 dark:text-graphite-400">
                        <th className="py-2.5 pr-4">Listing</th>
                        <th className="py-2.5 pr-4">Seller</th>
                        <th className="py-2.5 pr-4">Allocated</th>
                        <th className="py-2.5 pr-4">Unit Price</th>
                        <th className="py-2.5 pr-4">Est. Cost</th>
                        <th className="py-2.5 pr-4">Score</th>
                        <th className="py-2.5">Algorithm Explanation</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-graphite-100 dark:divide-graphite-800/70">
                      {result.allocations.map((alloc) => (
                        <tr key={alloc.listingId} className="align-top">
                          <td className="py-3 pr-4 font-mono text-xs text-graphite-900 dark:text-white">
                            #{alloc.listingId.slice(0, 8)}
                          </td>
                          <td className="py-3 pr-4 font-mono text-xs text-graphite-600 dark:text-graphite-300">
                            #{alloc.sellerId.slice(0, 8)}
                          </td>
                          <td className="py-3 pr-4 font-medium text-graphite-900 dark:text-white">
                            {formatEnergy(alloc.allocatedEnergy)}
                            <div className="text-[11px] font-normal text-graphite-400">
                              of {formatEnergy(alloc.availableEnergyAtQuote)}
                            </div>
                          </td>
                          <td className="py-3 pr-4 text-graphite-700 dark:text-graphite-200">
                            {formatPricePerUnit(alloc.pricePerUnit)}
                          </td>
                          <td className="py-3 pr-4 font-semibold text-emerald-600 dark:text-emerald-400">
                            {formatCurrency(alloc.estimatedCost)}
                          </td>
                          <td className="py-3 pr-4 font-mono text-xs text-graphite-600 dark:text-graphite-300">
                            {alloc.selectionScore.toFixed(2)}
                          </td>
                          <td className="py-3 text-xs text-graphite-600 dark:text-graphite-300">
                            {alloc.reason}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </CardContent>
            </Card>
          )}
        </motion.div>
      )}
    </RoleShell>
  );
}
