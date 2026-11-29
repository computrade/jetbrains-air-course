import { describe, expect, it } from 'vitest';
import { formatMoney, formatPercent, signClass } from './format';

describe('format', () => {
  it('formats money with dollar sign and thousands separators', () => {
    expect(formatMoney('107525.60')).toBe('$107,525.60');
    expect(formatMoney('1234567.00')).toBe('$1,234,567.00');
    expect(formatMoney('180.25')).toBe('$180.25');
    expect(formatMoney('-576.00')).toBe('-$576.00');
    expect(formatMoney('-1234.50')).toBe('-$1,234.50');
  });

  it('formats percent with a % sign', () => {
    expect(formatPercent('28.77')).toBe('28.77%');
    expect(formatPercent('-5.74')).toBe('-5.74%');
  });

  it('classifies by sign of the string', () => {
    expect(signClass('12.00')).toBe('gain');
    expect(signClass('-0.01')).toBe('loss');
    expect(signClass('0.00')).toBeUndefined();
    expect(signClass('-0.00')).toBeUndefined();
  });
});
