package com.latepass.model;

import java.time.OffsetDateTime;

/** One service of a journey. scheduledTime = scheduled ARRIVAL for the first leg, scheduled DEPARTURE for the connecting leg. */
public record Leg(TransportType type, String serviceNumber, String serviceName, OffsetDateTime scheduledTime) {}
