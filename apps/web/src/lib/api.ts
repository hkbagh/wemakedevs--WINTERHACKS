import type {
  AlternativesResponse,
  CreateJourneyRequest,
  FogSimulationRequest,
  FogSimulationResponse,
  JourneyHistoryResponse,
  JourneyResponse,
  LocationSearchResponse,
  PassResponse,
  RiskResponse,
  RouteMapResponse,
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
  let parsed: Record<string, unknown> = {};
  if (text) {
    try {
      const candidate = JSON.parse(text);
      if (candidate && typeof candidate === 'object') {
        parsed = candidate as Record<string, unknown>;
      } else {
        throw new ApiClientError(res.status, 'INVALID_RESPONSE', 'Unexpected response format from server.');
      }
    } catch (err) {
      if (err instanceof ApiClientError) throw err;
      if (!res.ok) {
        throw new ApiClientError(res.status, `HTTP_${res.status}`, `Request failed (HTTP ${res.status})`);
      }
      throw new ApiClientError(
        res.status,
        'INVALID_RESPONSE',
        'Server returned a non-JSON response. Please refresh and try again.'
      );
    }
  }

  if (!res.ok) {
    const code = typeof parsed.error === 'string' ? parsed.error : `HTTP_${res.status}`;
    const msg = typeof parsed.message === 'string' ? parsed.message : `Request failed (HTTP ${res.status})`;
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

export function getJourney(id: string, signal?: AbortSignal): Promise<JourneyResponse> {
  return requestJson<JourneyResponse>(`/api/journeys/${encodeURIComponent(id)}`, { signal });
}

export function getJourneyRisk(id: string, signal?: AbortSignal): Promise<RiskResponse> {
  return requestJson<RiskResponse>(`/api/journeys/${encodeURIComponent(id)}/risk`, { signal });
}

export function getJourneyAlternatives(id: string, signal?: AbortSignal): Promise<AlternativesResponse> {
  return requestJson<AlternativesResponse>(`/api/journeys/${encodeURIComponent(id)}/alternatives`, { signal });
}

export function getJourneyHistory(id: string, signal?: AbortSignal): Promise<JourneyHistoryResponse> {
  return requestJson<JourneyHistoryResponse>(`/api/journeys/${encodeURIComponent(id)}/history`, { signal });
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

export function verifyLatePass(passId: string, signal?: AbortSignal): Promise<VerifyPassResponse> {
  return requestJson<VerifyPassResponse>(`/api/passes/verify/${encodeURIComponent(passId)}`, { signal });
}

export function searchLocations(
  query: string,
  limit = 7,
  signal?: AbortSignal
): Promise<LocationSearchResponse> {
  const params = new URLSearchParams({ q: query, limit: String(limit) });
  return requestJson<LocationSearchResponse>(`/api/locations/search?${params.toString()}`, { signal });
}

export function resolveRouteMap(
  origin: string,
  transfer: string,
  destination: string,
  firstMode = 'TRAIN',
  connectingMode = 'BUS',
  signal?: AbortSignal
): Promise<RouteMapResponse> {
  const params = new URLSearchParams({ origin, transfer, destination, firstMode, connectingMode });
  return requestJson<RouteMapResponse>(`/api/locations/route?${params.toString()}`, { signal });
}
