// Completed sessions only. This scanner never creates portfolio orders.
export function scanStrength(bars, liquid, date, session) {
  const names = [...new Set(liquid)];
  const counts = new Map();
  const series = names.map(t => {
    const prices = new Map();
    for (const bar of bars[t] || []) {
      if (!Number.isFinite(bar.t)) continue;
      const d = session(bar.t);
      if (d <= date && Number.isFinite(bar.c) && bar.c > 0) prices.set(d, bar.c);
    }
    for (const d of prices.keys()) counts.set(d, (counts.get(d) || 0) + 1);
    return { t, prices };
  });
  const quorum = Math.floor(names.length / 2) + 1;
  const days = [...counts.keys()].filter(d => counts.get(d) >= quorum).sort().reverse().slice(0, 253);
  const watch = { date, universe: names.length, coverage: 0, years: 0,
    market: null, rising: [], trend: [] };
  if (days[0] !== date || days.length < 2) return watch;
  const daily = [];
  for (const { t, prices } of series) {
    const p = prices.get(date), prev = prices.get(days[1]);
    if (!p || !prev) continue;
    const day = 100 * (p / prev - 1);
    if (Math.abs(day) >= 50) continue; // same outlier guard as the virtual benchmark
    // Ignore windows with holes or a possible unadjusted corporate action.
    const a = days.map(d => prices.get(d));
    const valid = n => a.length > n && a.slice(0,n+1).every((v,i) =>
      v > 0 && (i === 0 || Math.abs(a[i-1] / v - 1) < 0.5));
    const ret = n => 100 * (p / a[n] - 1);
    const row = { t, day, week: valid(5) ? ret(5) : null };
    daily.push(row);
    if (!valid(252)) continue;
    watch.years++;
    const avg = start => a.slice(start, start + 200).reduce((s, v) => s + v, 0) / 200;
    const ma = avg(0), half = ret(126), year = ret(252);
    if (p > ma && ma > avg(20) && half > 0 && year > 0)
      watch.trend.push({ ...row, half, year, above: 100 * (p / ma - 1) });
  }
  watch.coverage = daily.length;
  if (daily.length >= quorum) watch.market = daily.reduce((s, r) => s + r.day, 0) / daily.length;
  watch.rising = daily.filter(r => r.day > 0)
    .sort((a,b) => b.day - a.day || a.t.localeCompare(b.t));
  watch.trend.sort((a,b) => b.half - a.half || b.year - a.year || a.t.localeCompare(b.t));
  return watch;
}
