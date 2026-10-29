import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from "recharts";

export interface VolumePoint {
  label: string;
  volume: number;
}

export function VolumeBarChart({ data }: { data: VolumePoint[] }) {
  return (
    <ResponsiveContainer width="100%" height={220}>
      <BarChart data={data} margin={{ top: 8, right: 8, left: -16, bottom: 0 }}>
        <CartesianGrid strokeDasharray="3 3" stroke="currentColor" className="text-graphite-100 dark:text-graphite-800" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 11 }} stroke="currentColor" className="text-graphite-400" tickLine={false} axisLine={false} />
        <YAxis tick={{ fontSize: 11 }} stroke="currentColor" className="text-graphite-400" tickLine={false} axisLine={false} width={36} />
        <Tooltip
          cursor={{ fill: "rgba(18,185,129,0.06)" }}
          content={({ active, payload, label }) =>
            active && payload?.length ? (
              <div className="rounded-lg border border-graphite-200 bg-white/95 px-3 py-2 text-xs shadow-lg dark:border-graphite-700 dark:bg-graphite-850/95">
                <p className="mb-1 font-medium text-graphite-500 dark:text-graphite-400">{label}</p>
                <p className="font-medium text-cyan-600 dark:text-cyan-400">{payload[0].value} kWh traded</p>
              </div>
            ) : null
          }
        />
        <Bar dataKey="volume" fill="#1cb4cb" radius={[4, 4, 0, 0]} />
      </BarChart>
    </ResponsiveContainer>
  );
}
