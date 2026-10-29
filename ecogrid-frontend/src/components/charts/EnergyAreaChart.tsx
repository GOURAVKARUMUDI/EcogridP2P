import { AreaChart, Area, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from "recharts";

export interface EnergyPoint {
  label: string;
  generated: number;
  consumed: number;
}

function ChartTooltip({ active, payload, label }: any) {
  if (!active || !payload?.length) return null;
  return (
    <div className="rounded-lg border border-graphite-200 bg-white/95 px-3 py-2 text-xs shadow-lg dark:border-graphite-700 dark:bg-graphite-850/95">
      <p className="mb-1 font-medium text-graphite-500 dark:text-graphite-400">{label}</p>
      {payload.map((entry: any) => (
        <p key={entry.dataKey} className="flex items-center gap-1.5 font-medium" style={{ color: entry.color }}>
          <span className="h-1.5 w-1.5 rounded-full" style={{ background: entry.color }} />
          {entry.name}: {entry.value.toFixed(2)} kWh
        </p>
      ))}
    </div>
  );
}

export function EnergyAreaChart({ data }: { data: EnergyPoint[] }) {
  return (
    <ResponsiveContainer width="100%" height={280}>
      <AreaChart data={data} margin={{ top: 8, right: 8, left: -16, bottom: 0 }}>
        <defs>
          <linearGradient id="genGradient" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#12b981" stopOpacity={0.35} />
            <stop offset="100%" stopColor="#12b981" stopOpacity={0} />
          </linearGradient>
          <linearGradient id="conGradient" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#1cb4cb" stopOpacity={0.3} />
            <stop offset="100%" stopColor="#1cb4cb" stopOpacity={0} />
          </linearGradient>
        </defs>
        <CartesianGrid strokeDasharray="3 3" stroke="currentColor" className="text-graphite-100 dark:text-graphite-800" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 11 }} stroke="currentColor" className="text-graphite-400" tickLine={false} axisLine={false} />
        <YAxis tick={{ fontSize: 11 }} stroke="currentColor" className="text-graphite-400" tickLine={false} axisLine={false} width={36} />
        <Tooltip content={<ChartTooltip />} />
        <Area type="monotone" dataKey="generated" name="Generated" stroke="#12b981" strokeWidth={2} fill="url(#genGradient)" />
        <Area type="monotone" dataKey="consumed" name="Consumed" stroke="#1cb4cb" strokeWidth={2} fill="url(#conGradient)" />
      </AreaChart>
    </ResponsiveContainer>
  );
}
