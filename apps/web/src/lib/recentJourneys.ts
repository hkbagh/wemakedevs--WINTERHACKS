import type { RiskStatus } from '../types/api';

const STORAGE_KEY = 'latepass_recent_journeys_v1';
const MAX_RECENT = 5;

export interface RecentJourneyEntry {
  journeyId: string;
  route: string;
  serviceNumber: string;
  status: RiskStatus;
  updatedAt: string;
}

export function loadRecentJourneys(): RecentJourneyEntry[] {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as RecentJourneyEntry[]) : [];
  } catch {
    return [];
  }
}

export function saveRecentJourney(entry: RecentJourneyEntry): void {
  try {
    const existing = loadRecentJourneys().filter((item) => item.journeyId !== entry.journeyId);
    const next = [entry, ...existing].slice(0, MAX_RECENT);
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
  } catch {
    // Ignore storage quota or private browsing errors.
  }
}

export function clearRecentJourneys(): void {
  try {
    window.localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Ignore storage errors.
  }
}
