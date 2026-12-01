const hasNonZeroDigit = /[1-9]/;

function groupThousands(digits: string): string {
  return digits.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
}

export function formatMoney(money: string): string {
  const negative = money.startsWith('-');
  const [whole = '0', cents = '00'] = (negative ? money.slice(1) : money).split(
    '.',
  );
  const sign = negative && hasNonZeroDigit.test(money) ? '-' : '';
  return `${sign}$${groupThousands(whole)}.${cents}`;
}

export function formatPercent(percent: string): string {
  const negative = percent.startsWith('-');
  const sign = negative && hasNonZeroDigit.test(percent) ? '-' : '';
  return `${sign}${negative ? percent.slice(1) : percent}%`;
}

export function formatMoneyAndPercent(money: string, percent: string): string {
  return `${formatMoney(money)} (${formatPercent(percent)})`;
}

export function signClass(value: string): 'gain' | 'loss' | undefined {
  if (!hasNonZeroDigit.test(value)) {
    return undefined;
  }
  return value.startsWith('-') ? 'loss' : 'gain';
}
