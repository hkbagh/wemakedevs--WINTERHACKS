export type TransportType = 'TRAIN' | 'BUS';

export type RiskStatus = 'SAFE' | 'WARNING' | 'HIGH_RISK' | 'MISSED' | 'UNKNOWN';

export type DataFreshness = 'FRESH' | 'AGING' | 'STALE' | 'MISSING';

export type VerificationStatus =
  | 'VERIFIED_BY_LATE_PASS'
  | 'INVALID'
  | 'INTEGRITY_CHECK_FAILED'
  | 'SOURCE_UNAVAILABLE';

export interface CreateJourneyRequest {
  origin: string;
  transferStation: string;
  destination: string;
  firstLeg: {
    serviceType: TransportType;
    serviceNumber: string;
    scheduledArrival: string;
  };
  connectingLeg: {
    serviceType: TransportType;
    serviceNumber?: string;
    scheduledDeparture: string;
  };
  transferTimeMinutes: number;
}

export interface LegResponse {
  serviceType: TransportType;
  serviceNumber: string;
  scheduledTime: string;
}

export interface JourneyResponse {
  journeyId: string;
  origin: string;
  transferStation: string;
  destination: string;
  firstLeg: LegResponse;
  connectingLeg: LegResponse;
  transferTimeMinutes: number;
  simulation: boolean;
  currentRiskStatus: RiskStatus;
  createdAt: string;
  updatedAt: string;
}

export interface TrainStatusResponse {
  serviceNumber: string;
  serviceName: string;
  available: boolean;
  delayMinutes: number | null;
  reason: string;
  source: string;
  sourceType: string;
  simulation: boolean;
  sourceUpdatedAt: string | null;
}

export interface WeatherResponse {
  location: string;
  latitude: number;
  longitude: number;
  available: boolean;
  visibilityMeters: number | null;
  temperatureC: number | null;
  relativeHumidityPct: number | null;
  weatherCode: number | null;
  observationType: string;
  source: string;
  sourceUpdatedAt: string | null;
  simulation: boolean;
}

export interface RiskResponse {
  journeyId: string;
  status: RiskStatus;
  usableBufferMinutes: number;
  expectedDelayMinutes: number | null;
  remainingBufferMinutes: number | null;
  scheduledArrival: string;
  expectedArrival: string | null;
  connectingDeparture: string;
  transferTimeMinutes: number;
  dataFreshness: DataFreshness;
  explanation: string;
  source: string;
  sourceUpdatedAt: string | null;
  simulation: boolean;
  train: TrainStatusResponse;
  weather: WeatherResponse;
}

export interface AlternativeItemResponse {
  id: string;
  transportType: TransportType;
  serviceNumber: string;
  serviceName: string;
  fromCity: string;
  toCity: string;
  departureTime: string;
  estimatedArrival: string;
  waitingMinutes: number;
  availabilityNote: string;
}

export interface AlternativesResponse {
  journeyId: string;
  transferStation: string;
  destination: string;
  source: string;
  sourceUpdatedAt: string | null;
  simulation: boolean;
  alternatives: AlternativeItemResponse[];
}

export interface FogSimulationRequest {
  journeyId: string;
  enabled: boolean;
  visibilityMeters?: number | null;
  simulatedDelayMinutes?: number | null;
}

export interface FogSimulationResponse {
  journeyId: string;
  simulation: boolean;
  visibilityMeters: number | null;
  simulatedDelayMinutes: number | null;
  risk: RiskResponse;
}

export interface PublicPassResponse {
  passId: string;
  origin: string;
  transferStation: string;
  destination: string;
  serviceNumber: string;
  station: string;
  reportedDelayMinutes: number;
  reportedReason: string;
  source: string;
  sourceType: string;
  sourceUpdatedAt: string | null;
  generatedAt: string;
  simulation: boolean;
  riskStatus: RiskStatus;
}

export interface PassResponse {
  pass: PublicPassResponse;
  verificationUrl: string;
  disclaimer: string;
}

export interface VerifyPassResponse {
  verificationStatus: VerificationStatus;
  message: string;
  simulation: boolean;
  thirdPartySource: boolean;
  pass: PublicPassResponse | null;
  checkedAt: string;
  disclaimer: string;
}

export interface JourneyHistoryItem {
  updateTimestamp: string;
  expectedArrival: string | null;
  reportedDelayMinutes: number | null;
  visibilityMeters: number | null;
  source: string;
  dataFreshness: DataFreshness;
  riskStatus: RiskStatus;
  remainingBufferMinutes: number | null;
  simulation: boolean;
}

export interface JourneyHistoryResponse {
  journeyId: string;
  updates: JourneyHistoryItem[];
}
