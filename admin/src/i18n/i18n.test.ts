import { describe, expect, it } from 'vitest';
import { translations } from './translations.ts';

describe('bilingual EN / HI translations', () => {
  it('has 100% key parity between English and Devanagari Hindi', () => {
    const enKeys = Object.keys(translations.en).sort();
    const hiKeys = Object.keys(translations.hi).sort();
    expect(hiKeys).toEqual(enKeys);
    for (const k of enKeys) {
      expect(translations.en[k as keyof typeof translations.en].trim().length).toBeGreaterThan(0);
      expect(translations.hi[k as keyof typeof translations.hi].trim().length).toBeGreaterThan(0);
    }
  });
});
