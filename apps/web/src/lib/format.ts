import type { RiskStatus } from '../types/api';

export function formatTime(iso: string | null | undefined): string {
  if (!iso) return 'Unavailable';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

export function formatClockOnly(iso: string | null | undefined): string {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat('en-IN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  }).format(date);
}

export function riskLabel(status: RiskStatus): string {
  switch (status) {
    case 'SAFE':
      return 'Safe connection';
    case 'WARNING':
      return 'Tight buffer';
    case 'HIGH_RISK':
      return 'High risk';
    case 'MISSED':
      return 'Likely missed';
    case 'UNKNOWN':
      return 'Uncertain / missing data';
  }
}

export function buildWhatsAppShareUrl(passUrl: string, origin: string, transferStation: string, destination: string): string {
  const message =
    `Hi, my ${origin} -> ${transferStation} -> ${destination} journey is delayed according to the latest update. ` +
    `Please see my Late Pass report for details: ${passUrl}`;
  return `https://wa.me/?text=${encodeURIComponent(message)}`;
}
