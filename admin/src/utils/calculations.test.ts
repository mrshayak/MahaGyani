import { describe, expect, it } from 'vitest';
import {
  buildCsv,
  buildYouTubeTimestampUrl,
  computeCacheHitMetric,
  currentIstWeekLabel,
  getSundayResetCountdown,
  parseTimestampToSeconds,
} from './calculations.ts';

describe('admin calculations', () => {
  it('computes safe API cache hit metric with zero divide-by-zero', () => {
    expect(computeCacheHitMetric([])).toEqual({ avgReuse: 0, totalPlays: 0, totalTests: 0, hitPercent: 0 });
    expect(computeCacheHitMetric([{ plays_count: 10 }, { plays_count: 20 }])).toEqual({
      avgReuse: 15,
      totalPlays: 30,
      totalTests: 2,
      hitPercent: 93.3,
    });
  });

  it('parses timestamps and builds clickable YouTube jump URLs', () => {
    expect(parseTimestampToSeconds('0:14:20')).toBe(860);
    expect(parseTimestampToSeconds('02:35')).toBe(155);
    expect(buildYouTubeTimestampUrl('dQw4w9WgXcQ', '0:14:20')).toBe('https://youtu.be/dQw4w9WgXcQ?t=860');
    expect(buildYouTubeTimestampUrl(null, '0:14:20')).toBeNull();
  });

  it('escapes CSV values cleanly including quotes and commas', () => {
    const csv = buildCsv(
      ['Name', 'Board', 'Score'],
      [['Rohit, Jr.', 'BSEB "12th"', 94.2]],
    );
    expect(csv).toContain('"Rohit, Jr."');
    expect(csv).toContain('"BSEB ""12th"""');
    expect(csv).toContain('94.2');
  });

  it('returns valid IST Sunday countdown and week label', () => {
    const cd = getSundayResetCountdown(new Date('2026-12-28T10:00:00Z'));
    expect(cd.days).toBeGreaterThanOrEqual(0);
    expect(cd.days).toBeLessThanOrEqual(7);
    expect(cd.label).toMatch(/\d+d \d+h \d+m/);
    expect(currentIstWeekLabel(new Date('2026-12-28T10:00:00Z'))).toMatch(/^\d{4}-W\d{2}$/);
  });
});
