import {CreditStatus} from '../api/credit-api';

export const STATUS_LABELS: Record<CreditStatus, string> = {
  PENDING: 'En attente',
  ACCEPTED: 'Acceptée',
  REJECTED: 'Refusée',
};

export const CHANNEL_LABELS = {ANGULAR: 'Angular', TELEGRAM: 'Telegram'} as const;

export function readableDelay(seconds: number | null): string {
  if (seconds === null) {
    return '—';
  }
  const units: [number, string][] = [[86400, 'j'], [3600, 'h'], [60, 'min'], [1, 's']];
  const parts: string[] = [];
  let rest = seconds;
  for (const [size, label] of units) {
    const count = Math.floor(rest / size);
    rest -= count * size;
    if (count > 0) {
      parts.push(`${count} ${label}`);
    }
  }
  return parts.slice(0, 2).join(' ') || 'moins de 1 s';
}
