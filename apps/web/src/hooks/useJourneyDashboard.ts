import { useCallback, useEffect, useRef, useState } from 'react';
import {
  generateLatePass,
  getJourney,
  getJourneyAlternatives,
  getJourneyHistory,
  getJourneyRisk,
  resolveRouteMap,
  toggleFogSimulation,
} from '../lib/api';
import { saveRecentJourney } from '../lib/recentJourneys';
import { playAlertChime } from '../lib/sound';
import type {
  AlternativesResponse,
  JourneyHistoryResponse,
  JourneyResponse,
  PassResponse,
  RiskResponse,
  RouteMapResponse,
} from '../types/api';

function isAbortError(err: unknown): boolean {
  return err instanceof DOMException && err.name === 'AbortError';
}

export function useJourneyDashboard(journeyId: string | undefined) {
  const [journey, setJourney] = useState<JourneyResponse | null>(null);
  const [risk, setRisk] = useState<RiskResponse | null>(null);
  const [alternatives, setAlternatives] = useState<AlternativesResponse | null>(null);
  const [history, setHistory] = useState<JourneyHistoryResponse | null>(null);
  const [routeMap, setRouteMap] = useState<RouteMapResponse | null>(null);
  const [passData, setPassData] = useState<PassResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [busySim, setBusySim] = useState(false);
  const [busyPass, setBusyPass] = useState(false);
  const [soundEnabled, setSoundEnabled] = useState(false);
  const [announcement, setAnnouncement] = useState('');
  const [error, setError] = useState<string | null>(null);

  const activeAbortRef = useRef<AbortController | null>(null);

  const fetchDashboard = useCallback(async (id: string, isInitial: boolean) => {
    activeAbortRef.current?.abort();
    const controller = new AbortController();
    activeAbortRef.current = controller;

    if (isInitial) {
      setLoading(true);
      setRouteMap(null);
    } else {
      setRefreshing(true);
    }
    setError(null);

    try {
      const [j, r] = await Promise.all([
        getJourney(id, controller.signal),
        getJourneyRisk(id, controller.signal),
      ]);
      if (controller.signal.aborted) return;
      setJourney(j);
      setRisk(r);
      saveRecentJourney({
        journeyId: j.journeyId,
        route: `${j.origin} → ${j.transferStation} → ${j.destination}`,
        serviceNumber: j.firstLeg.serviceNumber,
        status: r.status,
        updatedAt: j.updatedAt,
      });

      const [a, h] = await Promise.all([
        getJourneyAlternatives(id, controller.signal),
        getJourneyHistory(id, controller.signal),
      ]);
      if (controller.signal.aborted) return;
      setAlternatives(a);
      setHistory(h);

      resolveRouteMap(
        j.origin,
        j.transferStation,
        j.destination,
        j.firstLeg.serviceType,
        j.connectingLeg.serviceType,
        controller.signal
      )
        .then((rm) => {
          if (!controller.signal.aborted) setRouteMap(rm);
        })
        .catch(() => {
          if (!controller.signal.aborted) setRouteMap(null);
        });
    } catch (err) {
      if (isAbortError(err)) return;
      setError(err instanceof Error ? err.message : 'Unable to load journey dashboard.');
    } finally {
      if (!controller.signal.aborted) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  useEffect(() => {
    if (!journeyId || journeyId === 'undefined') {
      setError('Invalid journey ID. Please start a new connection check.');
      setLoading(false);
      return;
    }
    void fetchDashboard(journeyId, true);
    return () => {
      activeAbortRef.current?.abort();
    };
  }, [journeyId, fetchDashboard]);

  const refresh = useCallback(() => {
    if (journeyId) {
      void fetchDashboard(journeyId, false);
    }
  }, [journeyId, fetchDashboard]);

  const toggleFog = useCallback(
    async (enabled: boolean, delayMinutes = 75, visibilityMeters = 45) => {
      if (!journeyId) return;
      setBusySim(true);
      setError(null);
      try {
        const simRes = await toggleFogSimulation({
          journeyId,
          enabled,
          visibilityMeters: enabled ? visibilityMeters : undefined,
          simulatedDelayMinutes: enabled ? delayMinutes : undefined,
        });
        setRisk(simRes.risk);
        if (enabled && soundEnabled && (simRes.risk.status === 'HIGH_RISK' || simRes.risk.status === 'MISSED')) {
          playAlertChime();
        }
        setAnnouncement(
          enabled
            ? `Fog simulation enabled. Connection status is now ${simRes.risk.status}.`
            : `Fog simulation disabled. Connection status restored to ${simRes.risk.status}.`
        );
        const [j, a, h] = await Promise.all([
          getJourney(journeyId),
          getJourneyAlternatives(journeyId),
          getJourneyHistory(journeyId),
        ]);
        setJourney(j);
        setAlternatives(a);
        setHistory(h);
        saveRecentJourney({
          journeyId: j.journeyId,
          route: `${j.origin} → ${j.transferStation} → ${j.destination}`,
          serviceNumber: j.firstLeg.serviceNumber,
          status: simRes.risk.status,
          updatedAt: j.updatedAt,
        });
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Failed to update fog simulation.');
      } finally {
        setBusySim(false);
      }
    },
    [journeyId, soundEnabled]
  );

  const issuePass = useCallback(async () => {
    if (!journeyId) return;
    setBusyPass(true);
    setError(null);
    try {
      const reason = risk?.simulation ? 'Dense winter fog (simulation)' : risk?.train.reason;
      const created = await generateLatePass(journeyId, reason);
      setPassData(created);
      setAnnouncement(`Generated Late Pass ${created.pass.passId}.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to issue Late Pass.');
    } finally {
      setBusyPass(false);
    }
  }, [journeyId, risk]);

  return {
    journey,
    risk,
    alternatives,
    history,
    routeMap,
    passData,
    setPassData,
    loading,
    refreshing,
    busySim,
    busyPass,
    soundEnabled,
    setSoundEnabled,
    announcement,
    error,
    refresh,
    toggleFog,
    issuePass,
  };
}
