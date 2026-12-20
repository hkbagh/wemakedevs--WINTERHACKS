package com.team_monk.backend.dto;

import com.team_monk.backend.domain.model.DataFreshness;
import com.team_monk.backend.domain.model.RiskStatus;
import com.team_monk.backend.domain.model.TransportType;
import com.team_monk.backend.domain.model.VerificationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Request and response DTO contracts aligned with {@code documentation/api-contract.md}.
 */
public final class LatePassDtos {

    private LatePassDtos() {
    }

    public record FirstLegRequest(
            @NotNull TransportType serviceType,
            @NotBlank @Size(max = 32) String serviceNumber,
            @NotBlank @Size(max = 64) String scheduledArrival
    ) {
    }

    public record ConnectingLegRequest(
            @NotNull TransportType serviceType,
            @Size(max = 32) String serviceNumber,
            @NotBlank @Size(max = 64) String scheduledDeparture
    ) {
    }

    public record CreateJourneyRequest(
            @NotBlank @Size(max = 80) String origin,
            @NotBlank @Size(max = 80) String transferStation,
            @NotBlank @Size(max = 80) String destination,
            @NotNull @Valid FirstLegRequest firstLeg,
            @NotNull @Valid ConnectingLegRequest connectingLeg,
            @NotNull @Min(0) @Max(360) Integer transferTimeMinutes
    ) {
    }

    public record LegResponse(
            TransportType serviceType,
            String serviceNumber,
            OffsetDateTime scheduledTime
    ) {
    }

    public record JourneyResponse(
            String journeyId,
            String origin,
            String transferStation,
            String destination,
            LegResponse firstLeg,
            LegResponse connectingLeg,
            int transferTimeMinutes,
            boolean simulation,
            RiskStatus currentRiskStatus,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    public record TrainStatusResponse(
            String serviceNumber,
            String serviceName,
            boolean available,
            Integer delayMinutes,
            String reason,
            String source,
            String sourceType,
            boolean simulation,
            OffsetDateTime sourceUpdatedAt
    ) {
    }

    public record WeatherResponse(
            String location,
            double latitude,
            double longitude,
            boolean available,
            Integer visibilityMeters,
            Double temperatureC,
            Integer relativeHumidityPct,
            Integer weatherCode,
            String observationType,
            String source,
            OffsetDateTime sourceUpdatedAt,
            boolean simulation
    ) {
    }

    public record RiskResponse(
            String journeyId,
            RiskStatus status,
            long usableBufferMinutes,
            Integer expectedDelayMinutes,
            Long remainingBufferMinutes,
            OffsetDateTime scheduledArrival,
            OffsetDateTime expectedArrival,
            OffsetDateTime connectingDeparture,
            int transferTimeMinutes,
            DataFreshness dataFreshness,
            String explanation,
            String source,
            OffsetDateTime sourceUpdatedAt,
            boolean simulation,
            TrainStatusResponse train,
            WeatherResponse weather,
            int effectiveTransferMinutes,
            int weatherDelayMinutes,
            int stalenessBufferMinutes,
            Long effectiveRemainingBufferMinutes,
            int confidencePercent,
            int riskScore,
            List<RiskFactorResponse> factors
    ) {
    }

    public record AlternativeItemResponse(
            String id,
            TransportType transportType,
            String serviceNumber,
            String serviceName,
            String fromCity,
            String toCity,
            String departureTime,
            String estimatedArrival,
            long waitingMinutes,
            String availabilityNote
    ) {
    }

    public record AlternativesResponse(
            String journeyId,
            String transferStation,
            String destination,
            String source,
            OffsetDateTime sourceUpdatedAt,
            boolean simulation,
            List<AlternativeItemResponse> alternatives
    ) {
    }

    public record FogSimulationRequest(
            @NotBlank @Size(max = 64) String journeyId,
            boolean enabled,
            @Min(0) @Max(10000) Integer visibilityMeters,
            @Min(0) @Max(1440) Integer simulatedDelayMinutes
    ) {
    }

    public record FogSimulationResponse(
            String journeyId,
            boolean simulation,
            Integer visibilityMeters,
            Integer simulatedDelayMinutes,
            RiskResponse risk
    ) {
    }

    public record CreatePassRequest(
            @NotBlank @Size(max = 64) String journeyId,
            @Size(max = 200) String reason
    ) {
    }

    public record PublicPassResponse(
            String passId,
            String origin,
            String transferStation,
            String destination,
            String serviceNumber,
            String station,
            int reportedDelayMinutes,
            String reportedReason,
            String source,
            String sourceType,
            OffsetDateTime sourceUpdatedAt,
            OffsetDateTime generatedAt,
            boolean simulation,
            RiskStatus riskStatus
    ) {
    }

    public record PassResponse(
            PublicPassResponse pass,
            String verificationUrl,
            String disclaimer
    ) {
    }

    public record VerifyPassResponse(
            VerificationStatus verificationStatus,
            String message,
            boolean simulation,
            boolean thirdPartySource,
            PublicPassResponse pass,
            OffsetDateTime checkedAt,
            String disclaimer
    ) {
    }

    public record JourneyHistoryItem(
            OffsetDateTime updateTimestamp,
            OffsetDateTime expectedArrival,
            Integer reportedDelayMinutes,
            Integer visibilityMeters,
            String source,
            DataFreshness dataFreshness,
            RiskStatus riskStatus,
            Long remainingBufferMinutes,
            boolean simulation
    ) {
    }

    public record JourneyHistoryResponse(
            String journeyId,
            List<JourneyHistoryItem> updates
    ) {
    }

    public record MonitorRunResponse(
            int journeysEvaluated,
            int alertsSent,
            int alertsSkipped,
            int alertsFailed,
            OffsetDateTime executedAt
    ) {
    }

    public record LocationSuggestion(
            String name,
            String code,
            String state,
            double lat,
            double lon,
            String source
    ) {
    }

    public record LocationSearchResponse(
            String query,
            List<LocationSuggestion> results
    ) {
    }

    public record RouteLocationPoint(
            String label,
            String resolvedName,
            String code,
            String state,
            double lat,
            double lon,
            boolean resolved,
            String source
    ) {
    }

    public record RouteCoordinate(double lat, double lon) {
    }

    public record RouteWaypoint(String name, double lat, double lon) {
    }

    public record RouteMapResponse(
            RouteLocationPoint origin,
            RouteLocationPoint transfer,
            RouteLocationPoint destination,
            Double firstLegDistanceKm,
            Double connectingLegDistanceKm,
            Double totalDistanceKm,
            List<RouteCoordinate> firstLegPath,
            List<RouteCoordinate> connectingLegPath,
            List<RouteWaypoint> waypoints,
            String geometrySource
    ) {
    }

    public record RiskFactorResponse(
            String name,
            int impactMinutes,
            String severity,
            String detail
    ) {
    }
}
