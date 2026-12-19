import type {
  AlternativesResponse,
  CreateJourneyRequest,
  FogSimulationRequest,
  FogSimulationResponse,
  JourneyHistoryResponse,
  JourneyResponse,
  PassResponse,
  RiskResponse,
  VerifyPassResponse,
} from '../types/api';

const BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined)?.replace(/\/$/, '') ?? '';

export class ApiClientError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details: string[];

  constructor(status: number, code: string, message: string, details: string[] = []) {
    super(message);
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

async function requestJson<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${BASE_URL}${path}`, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
      ...(init?.headers ?? {}),
    },
  });

  const text = await res.text();
  const parsed = text ? (JSON.parse(text) as Record<string, unknown>) : {};

  if (!res.ok) {
    const code = typeof parsed.error === 'string' ? parsed.error : `HTTP_${res.status}`;
    const msg = typeof parsed.message === 'string' ? parsed.message : 'Request failed';
    const details = Array.isArray(parsed.details) ? parsed.details.map(String) : [];
    throw new ApiClientError(res.status, code, msg, details);
  }

  return parsed as T;
}

export function createJourney(payload: CreateJourneyRequest): Promise<JourneyResponse> {
  return requestJson<JourneyResponse>('/api/journeys', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function getJourney(id: string): Promise<JourneyResponse> {
  return requestJson<JourneyResponse>(`/api/journeys/${encodeURIComponent(id)}`);
}

export function getJourneyRisk(id: string): Promise<RiskResponse> {
  return requestJson<RiskResponse>(`/api/journeys/${encodeURIComponent(id)}/risk`);
}

export function getJourneyAlternatives(id: string): Promise<AlternativesResponse> {
  return requestJson<AlternativesResponse>(`/api/journeys/${encodeURIComponent(id)}/alternatives`);
}

export function getJourneyHistory(id: string): Promise<JourneyHistoryResponse> {
  return requestJson<JourneyHistoryResponse>(`/api/journeys/${encodeURIComponent(id)}/history`);
}

export function toggleFogSimulation(payload: FogSimulationRequest): Promise<FogSimulationResponse> {
  return requestJson<FogSimulationResponse>('/api/simulation/fog', {
    method: 'POST',
    body: JSON.stringify(payload),
  });
}

export function generateLatePass(journeyId: string, reason?: string): Promise<PassResponse> {
  return requestJson<PassResponse>('/api/passes', {
    method: 'POST',
    body: JSON.stringify({ journeyId, reason: reason?.trim() || undefined }),
  });
}

export function verifyLatePass(passId: string): Promise<VerifyPassResponse> {
  return requestJson<VerifyPassResponse>(`/api/passes/verify/${encodeURIComponent(passId)}`);
}
