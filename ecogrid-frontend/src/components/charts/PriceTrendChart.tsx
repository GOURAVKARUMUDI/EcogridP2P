import { LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from "recharts";

export interface PricePoint {
  label: string;
  price: number;
}

function PriceTooltip({ active, payload, label }: any) {
  if (!active || !payload?.length) return null;
  return (
    <div className="rounded-lg border border-graphite-200 bg-white/95 px-3 py-2 text-xs shadow-lg dark:border-graphite-700 dark:bg-graphite-850/95">
      <p className="mb-1 font-medium text-graphite-500 dark:text-graphite-400">{label}</p>
      <p className="font-medium text-emerald-600 dark:text-emerald-400">₹{payload[0].value.toFixed(2)}/kWh</p>
    </div>
  );
}

export function PriceTrendChart({ data }: { data: PricePoint[] }) {
  return (
    <ResponsiveContainer width="100%" height={220}>
      <LineChart data={data} margin={{ top: 8, right: 8, left: -16, bottom: 0 }}>
        <CartesianGrid strokeDasharray="3 3" stroke="currentColor" className="text-graphite-100 dark:text-graphite-800" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 11 }} stroke="currentColor" className="text-graphite-400" tickLine={false} axisLine={false} />
        <YAxis tick={{ fontSize: 11 }} stroke="currentColor" className="text-graphite-400" tickLine={false} axisLine={false} width={36} />
        <Tooltip content={<PriceTooltip />} />
        <Line type="monotone" dataKey="price" stroke="#12b981" strokeWidth={2.5} dot={{ r: 3, fill: "#12b981" }} activeDot={{ r: 5 }} />
      </LineChart>
    </ResponsiveContainer>
  );
}
