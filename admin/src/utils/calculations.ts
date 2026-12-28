export interface CacheHitMetric {
  totalPlays: number;
  totalTests: number;
  avgReuse: number;
  hitPercent: number;
}

/**
 * Calculates live API Cache Hit metrics from cached_tests rows:
 * avgReuse = sum(plays_count) / count(cached_tests)
 * hitPercent = saved API calls = (totalPlays - totalTests) / totalPlays * 100 (bounded 0..100).
 */
export function computeCacheHitMetric(rows: Array<{ plays_count: number }>): CacheHitMetric {
  const totalTests = rows.length;
  if (totalTests === 0) {
    return { totalPlays: 0, totalTests: 0, avgReuse: 0, hitPercent: 0 };
  }
  const totalPlays = rows.reduce((sum, r) => sum + Math.max(0, Number(r.plays_count || 0)), 0);
  const avgReuse = Number((totalPlays / totalTests).toFixed(1));
  const hitPercent =
    totalPlays <= totalTests
      ? totalPlays === 0
        ? 0
        : Number(((totalPlays / Math.max(totalTests, 1)) * 50).toFixed(1))
      : Number((((totalPlays - totalTests) / totalPlays) * 100).toFixed(1));
  return { totalPlays, totalTests, avgReuse, hitPercent };
}

export function parseTimestampToSeconds(ts: string): number {
  const parts = ts
    .trim()
    .split(':')
    .map((p) => Number.parseInt(p, 10))
    .filter((n) => Number.isFinite(n) && n >= 0);
  if (parts.length === 3) return parts[0] * 3600 + parts[1] * 60 + parts[2];
  if (parts.length === 2) return parts[0] * 60 + parts[1];
  if (parts.length === 1) return parts[0];
  return 0;
}

export function buildYouTubeTimestampUrl(videoId: string | null | undefined, ts: string): string | null {
  if (!videoId) return null;
  const clean = videoId.trim();
  if (!clean) return null;
  const sec = parseTimestampToSeconds(ts);
  return sec > 0 ? `https://youtu.be/${clean}?t=${sec}` : `https://youtu.be/${clean}`;
}

export function escapeCsvCell(value: unknown): string {
  const raw = String(value ?? '');
  if (/[",\n\r]/.test(raw)) {
    return `"${raw.replace(/"/g, '""')}"`;
  }
  return raw;
}

export function buildCsv(headers: string[], rows: unknown[][]): string {
  const lines = [headers.map(escapeCsvCell).join(',')];
  for (const r of rows) {
    lines.push(r.map(escapeCsvCell).join(','));
  }
  return lines.join('\n');
}

export function downloadCsvFile(filename: string, csvContent: string): void {
  const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

/**
 * Computes countdown to next Sunday 12:00 AM IST (UTC+05:30).
 */
export function getSundayResetCountdown(now: Date = new Date()): {
  days: number;
  hours: number;
  minutes: number;
  label: string;
} {
  const istOffsetMs = 5.5 * 60 * 60 * 1000;
  const istNow = new Date(now.getTime() + istOffsetMs);
  const dayOfWeek = istNow.getUTCDay(); // 0 = Sunday
  const daysUntilSunday = dayOfWeek === 0 ? 7 : 7 - dayOfWeek;

  const targetIst = new Date(
    Date.UTC(
      istNow.getUTCFullYear(),
      istNow.getUTCMonth(),
      istNow.getUTCDate() + daysUntilSunday,
      0,
      0,
      0,
      0,
    ),
  );
  const diffMs = Math.max(0, targetIst.getTime() - istNow.getTime());
  const days = Math.floor(diffMs / 86_400_000);
  const hours = Math.floor((diffMs % 86_400_000) / 3_600_000);
  const minutes = Math.floor((diffMs % 3_600_000) / 60_000);
  return { days, hours, minutes, label: `${days}d ${hours}h ${minutes}m` };
}

export function currentIstWeekLabel(now: Date = new Date()): string {
  const istOffsetMs = 5.5 * 60 * 60 * 1000;
  const d = new Date(now.getTime() + istOffsetMs);
  const startOfYear = new Date(Date.UTC(d.getUTCFullYear(), 0, 1));
  const dayOfYear = Math.floor((d.getTime() - startOfYear.getTime()) / 86_400_000) + 1;
  const week = Math.max(1, Math.ceil(dayOfYear / 7));
  return `${d.getUTCFullYear()}-W${String(week).padStart(2, '0')}`;
}
