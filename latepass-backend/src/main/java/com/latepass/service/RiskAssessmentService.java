package com.latepass.service;

import com.latepass.config.AppProperties;
import com.latepass.dto.Dtos.Alert;
import com.latepass.dto.Dtos.RiskResponse;
import com.latepass.dto.Dtos.Thresholds;
import com.latepass.dto.Dtos.TrainStatus;
import com.latepass.dto.Dtos.WeatherInfo;
import com.latepass.model.Journey;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.OffsetDateTime;

/** Gathers train + weather inputs and runs the single RiskEngine. Has no side effects on stored data. */
@Service
public class RiskAssessmentService {
    private final TrainStatusService trains;
    private final WeatherService weather;
    private final RiskEngine engine;
    private final SimulationService simulation;
    private final AppProperties props;
    private final Clock clock;

    public RiskAssessmentService(TrainStatusService trains, WeatherService weather, RiskEngine engine,
                                 SimulationService simulation, AppProperties props, Clock clock) {
        this.trains = trains;
        this.weather = weather;
        this.engine = engine;
        this.simulation = simulation;
        this.props = props;
        this.clock = clock;
    }

    public RiskResponse assess(Journey j) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        TrainStatus train = trains.getStatus(j.firstLeg().serviceNumber());
        WeatherInfo wx = weather.get(j.transferStation(), null, null);

        RiskResult r = engine.evaluate(new RiskInput(
                j.firstLeg().scheduledTime(), train.delayMinutes(), j.connectingLeg().scheduledTime(),
                j.transferMinutes(), train.updatedAt(), now));

        Alert alert = switch (r.status()) {
            case WARNING -> new Alert("WARNING", "Your connection to " + j.destination() + " is getting tight: "
                    + r.remainingBufferMinutes() + " min of spare time remain.");
            case HIGH_RISK -> new Alert("DANGER", "High risk of missing your connection at " + j.transferStation()
                    + ": only " + r.remainingBufferMinutes() + " min of spare time remain.");
            case MISSED -> new Alert("DANGER", "You are expected to miss your connection at " + j.transferStation()
                    + ". See the alternative services.");
            default -> null;
        };

        return new RiskResponse(j.journeyId(), r.status(), j.firstLeg().scheduledTime(), r.expectedArrival(),
                j.connectingLeg().scheduledTime(), j.transferMinutes(), r.usableBufferMinutes(),
                r.expectedDelayMinutes(), r.remainingBufferMinutes(), r.explanation(), r.dataStale(),
                simulation.isEnabled(), train, wx,
                new Thresholds(props.risk().safeMinutes(), props.risk().warningMinutes(), props.risk().maxStatusAgeMinutes()),
                alert, now);
    }
}
