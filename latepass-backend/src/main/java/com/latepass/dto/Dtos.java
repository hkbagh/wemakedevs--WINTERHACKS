package com.latepass.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.latepass.model.RiskStatus;
import com.latepass.model.TransportType;
import com.latepass.model.VerificationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

/** All request/response bodies of the REST API. */
public final class Dtos {
    private Dtos() {}

    // ---------- requests ----------

    /** scheduledTime: ISO-8601, e.g. "2026-12-21T10:00" (app zone) or "2026-12-21T10:00:00+05:30". */
    public record LegInput(
            @NotNull TransportType type,
            @NotBlank @Size(max = 30) String serviceNumber,
            @Size(max = 80) String serviceName,
            @NotBlank String scheduledTime) {}

    public record CreateJourneyRequest(
            @NotBlank @Size(max = 80) String origin,
            @NotBlank @Size(max = 80) String transferStation,
            @NotBlank @Size(max = 80) String destination,
            @NotNull @Valid LegInput firstLeg,        // scheduledTime = scheduled ARRIVAL at the transfer station
            @NotNull @Valid LegInput connectingLeg,   // scheduledTime = scheduled DEPARTURE from the transfer station
            @Min(0) @Max(180) Integer transferMinutes) {}

    public record FogRequest(
            @NotNull Boolean enabled,
            @Min(0) @Max(10000) Integer visibilityMeters,
            @Min(0) @Max(1440) Integer delayMinutes) {}

    public record CreatePassRequest(
            @NotBlank @Size(max = 40) String journeyId,
            @Size(max = 120) String reason) {}

    // ---------- external-data views ----------

    public record TrainStatus(
            String trainNumber,
            String trainName,
            Integer delayMinutes,
            String reason,
            String source,
            String sourceType,          // SAMPLE | SIMULATION | LIVE | NONE
            OffsetDateTime updatedAt,
            boolean simulated,
            boolean available) {}

    public record WeatherInfo(
            String location,
            Integer visibilityMeters,
            Double temperatureC,
            Integer humidityPercent,
            String weatherType,         // FORECAST_MODEL | SAMPLE | SIMULATED
            String source,
            OffsetDateTime forecastTime,
            OffsetDateTime fetchedAt,
            boolean simulated,
            boolean live,
            String note) {
        public WeatherInfo withNote(String n) {
            return new WeatherInfo(location, visibilityMeters, temperatureC, humidityPercent, weatherType, source,
                    forecastTime, fetchedAt, simulated, live, n);
        }
    }

    // ---------- simulation ----------

    public record FogStatus(
            boolean enabled,
            int visibilityMeters,
            Integer delayOverrideMinutes,
            int defaultDelayMinutes,
            OffsetDateTime updatedAt,
            String label) {}

    // ---------- risk ----------

    public record Thresholds(int safeMinutes, int warningMinutes, int maxStatusAgeMinutes) {}

    public record Alert(String level, String message) {}

    public record RiskResponse(
            String journeyId,
            RiskStatus status,
            OffsetDateTime scheduledArrival,
            OffsetDateTime expectedArrival,
            OffsetDateTime connectingDeparture,
            int transferMinutes,
            long usableBufferMinutes,
            Integer expectedDelayMinutes,
            Long remainingBufferMinutes,
            String explanation,
            boolean dataStale,
            boolean simulation,
            TrainStatus train,
            WeatherInfo weather,
            Thresholds thresholds,
            Alert alert,
            OffsetDateTime evaluatedAt) {}

    // ---------- alternatives ----------

    public record Alternative(
            String id,
            String type,
            String name,
            String serviceNumber,
            String from,
            String to,
            OffsetDateTime departureTime,
            OffsetDateTime estimatedArrival,
            long waitingMinutes,
            String source,
            String availability) {}

    public record AlternativesResponse(
            String journeyId,
            String from,
            String to,
            RiskStatus riskStatus,
            OffsetDateTime earliestBoardingTime,
            String basis,
            String source,
            boolean sample,
            List<Alternative> alternatives,
            String message,
            String disclaimer) {}

    // ---------- late pass ----------

    /** Public view of a pass - deliberately contains no journeyId, contact details or integrity data. */
    public record PublicPass(
            String passId,
            String origin,
            String transferStation,
            String destination,
            String serviceNumber,
            String station,
            Integer reportedDelayMinutes,
            String reportedReason,
            String source,
            String sourceType,
            OffsetDateTime sourceUpdatedAt,
            OffsetDateTime generatedAt,
            boolean simulation,
            RiskStatus riskStatus) {}

    public record PassResponse(PublicPass pass, String verificationUrl, String disclaimer) {}

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record VerifyResponse(
            VerificationStatus verificationStatus,
            String message,
            boolean simulation,
            boolean thirdPartyData,
            PublicPass pass,
            OffsetDateTime verifiedAt,
            String disclaimer) {}
}
