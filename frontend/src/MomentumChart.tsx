import {
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
export default function MomentumChart({
  data,
  compact,
}: {
  data: { over: string; runs: number }[];
  compact: boolean;
}) {
  return (
    <ResponsiveContainer width="100%" height={compact ? 170 : 260}>
      <BarChart
        data={data}
        margin={{ top: 10, right: 16, left: -24, bottom: 0 }}
      >
        <CartesianGrid
          vertical={false}
          stroke="#27313e"
          strokeDasharray="3 5"
        />
        <XAxis
          dataKey="over"
          tick={{ fill: "#8b99ac", fontSize: 11 }}
          axisLine={false}
          tickLine={false}
        />
        <YAxis
          tick={{ fill: "#8b99ac", fontSize: 11 }}
          axisLine={false}
          tickLine={false}
          allowDecimals={false}
        />
        <Tooltip
          cursor={{ fill: "#ffffff08" }}
          contentStyle={{
            background: "#17212d",
            border: "1px solid #334152",
            borderRadius: 8,
            color: "#edf4f8",
          }}
        />
        <Bar
          name="Runs"
          dataKey="runs"
          fill="#4edcb3"
          radius={[4, 4, 0, 0]}
          maxBarSize={26}
        />
      </BarChart>
    </ResponsiveContainer>
  );
}
