import { useEffect, useRef, useState } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { MapPinned, Route } from 'lucide-react';
import type { RiskStatus, RouteMapResponse } from '../../types/api';
import { Badge } from '../ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '../ui/card';

interface RouteMapCardProps {
  route: RouteMapResponse;
  riskStatus: RiskStatus;
  simulation: boolean;
  visibilityMeters: number | null;
}

function legColor(status: RiskStatus, simulation: boolean): string {
  if (simulation) return '#4338ca';
  switch (status) {
    case 'SAFE':
      return '#0f766e';
    case 'WARNING':
      return '#b45309';
    case 'HIGH_RISK':
    case 'MISSED':
      return '#be123c';
    case 'UNKNOWN':
      return '#475569';
  }
}

function createPinIcon(label: string, color: string): L.DivIcon {
  return L.divIcon({
    className: '',
    html: `<div style="display:flex;align-items:center;gap:4px;transform:translate(-50%,-50%);white-space:nowrap;">
      <span style="width:12px;height:12px;border-radius:9999px;background:${color};border:2px solid #ffffff;box-shadow:0 1px 4px rgba(15,23,42,0.4);display:inline-block;"></span>
      <span style="background:rgba(255,255,255,0.96);color:#0f172a;font-family:Plus Jakarta Sans,sans-serif;font-size:11px;font-weight:600;padding:2px 6px;border-radius:6px;border:1px solid #cbd5e1;box-shadow:0 1px 3px rgba(15,23,42,0.14);">${label}</span>
    </div>`,
    iconSize: [0, 0],
    iconAnchor: [0, 0],
  });
}

function escapeHtml(raw: string): string {
  return raw.replace(/[&<>"']/g, (ch) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch] ?? ch));
}

function geometryLabel(source: string): string {
  if (source.includes('OSRM_RAIL_CORRIDOR')) return 'Rail corridor route';
  if (source.includes('OSRM_CORRIDOR')) return 'Corridor route';
  if (source.includes('CURATED_RAIL_CORRIDOR')) return 'Rail junction corridor';
  return 'Estimated corridor';
}

export function RouteMapCard({ route, riskStatus, simulation, visibilityMeters }: RouteMapCardProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<L.Map | null>(null);
  const [tilesUnavailable, setTilesUnavailable] = useState(false);

  const points = [route.origin, route.transfer, route.destination].filter((p) => p.resolved);
  const accentColor = legColor(riskStatus, simulation);

  useEffect(() => {
    const el = containerRef.current;
    if (!el || points.length === 0) return;

    setTilesUnavailable(false);
    if (mapRef.current) {
      mapRef.current.remove();
      mapRef.current = null;
    }

    const map = L.map(el, {
      scrollWheelZoom: false,
      attributionControl: true,
    });
    mapRef.current = map;

    const cartoKey = import.meta.env.VITE_CARTO_API_KEY?.trim();
    const tileUrl = cartoKey
      ? `https://basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}.png?key=${encodeURIComponent(cartoKey)}`
      : 'https://{s}.basemaps.cartocdn.com/light_all/{z}/{x}/{y}{r}.png';

    const tileLayer = L.tileLayer(tileUrl, {
      attribution: '&copy; OpenStreetMap &copy; CARTO',
      maxZoom: 18,
    });
    tileLayer.on('tileerror', () => setTilesUnavailable(true));
    tileLayer.addTo(map);

    const leg1Coords: L.LatLngExpression[] =
      route.firstLegPath && route.firstLegPath.length >= 2
        ? route.firstLegPath.map((c) => [c.lat, c.lon])
        : route.origin.resolved && route.transfer.resolved
          ? [
              [route.origin.lat, route.origin.lon],
              [route.transfer.lat, route.transfer.lon],
            ]
          : [];

    if (leg1Coords.length >= 2) {
      L.polyline(leg1Coords, { color: '#ffffff', weight: 7, opacity: 0.9, lineCap: 'round', lineJoin: 'round' }).addTo(map);
      L.polyline(leg1Coords, { color: accentColor, weight: 4, opacity: 0.95, lineCap: 'round', lineJoin: 'round' }).addTo(map);
    }

    const leg2Coords: L.LatLngExpression[] =
      route.connectingLegPath && route.connectingLegPath.length >= 2
        ? route.connectingLegPath.map((c) => [c.lat, c.lon])
        : route.transfer.resolved && route.destination.resolved
          ? [
              [route.transfer.lat, route.transfer.lon],
              [route.destination.lat, route.destination.lon],
            ]
          : [];

    if (leg2Coords.length >= 2) {
      L.polyline(leg2Coords, { color: '#ffffff', weight: 6, opacity: 0.85, lineCap: 'round', lineJoin: 'round' }).addTo(map);
      L.polyline(leg2Coords, {
        color: '#334155',
        weight: 3.25,
        dashArray: '7 7',
        opacity: 0.9,
        lineCap: 'round',
      }).addTo(map);
    }

    if (route.transfer.resolved) {
      const fogRadiusMeters = visibilityMeters !== null && visibilityMeters < 500 ? 45000 : 25000;
      L.circle([route.transfer.lat, route.transfer.lon], {
        radius: fogRadiusMeters,
        color: accentColor,
        weight: 1.5,
        fillColor: accentColor,
        fillOpacity: simulation || (visibilityMeters !== null && visibilityMeters < 500) ? 0.16 : 0.08,
      }).addTo(map);
    }

    route.waypoints?.forEach((wp) => {
      const marker = L.circleMarker([wp.lat, wp.lon], {
        radius: 4,
        color: '#0f172a',
        weight: 1.5,
        fillColor: '#ffffff',
        fillOpacity: 1,
      }).addTo(map);
      marker.bindTooltip(escapeHtml(wp.name), { direction: 'top', offset: [0, -4] });
    });

    const addMarker = (pt: typeof route.origin, role: string, color: string) => {
      if (!pt.resolved) return;
      const safeName = escapeHtml(pt.resolvedName);
      const codeSuffix = pt.code ? ` (${escapeHtml(pt.code)})` : '';
      const marker = L.marker([pt.lat, pt.lon], {
        icon: createPinIcon(`${safeName}${codeSuffix}`, color),
      }).addTo(map);
      const visText =
        role === 'Transfer hub' && visibilityMeters !== null ? `<br/>Visibility: ${visibilityMeters} m` : '';
      marker.bindPopup(`<strong>${safeName}${codeSuffix}</strong><br/>${escapeHtml(role)}${visText}`);
    };

    addMarker(route.origin, 'Origin', '#0f172a');
    addMarker(route.transfer, 'Transfer hub', accentColor);
    addMarker(route.destination, 'Destination', '#334155');

    const boundCoords: L.LatLngExpression[] = [
      ...leg1Coords,
      ...leg2Coords,
      ...points.map((p) => [p.lat, p.lon] as [number, number]),
    ];

    if (boundCoords.length <= 1 && points.length === 1) {
      map.setView([points[0].lat, points[0].lon], 7);
    } else if (boundCoords.length >= 2) {
      const bounds = L.latLngBounds(boundCoords);
      map.fitBounds(bounds, { padding: [36, 48], maxZoom: 11 });
    }

    const raf = window.requestAnimationFrame(() => map.invalidateSize());

    return () => {
      window.cancelAnimationFrame(raf);
      map.remove();
      mapRef.current = null;
    };
  }, [route, accentColor, simulation, visibilityMeters, points.length]);

  return (
    <Card>
      <CardHeader className="pb-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <MapPinned className="h-4 w-4 text-muted-foreground" aria-hidden="true" />
            <CardTitle className="text-sm">Route &amp; transfer visibility map</CardTitle>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {route.geometrySource ? (
              <Badge variant="outline" className="text-[11px]">
                {geometryLabel(route.geometrySource)}
              </Badge>
            ) : null}
            {route.totalDistanceKm !== null ? (
              <Badge variant="secondary" className="font-mono">
                <Route className="h-3 w-3" aria-hidden="true" />
                {route.totalDistanceKm} km
                {route.firstLegDistanceKm !== null && route.connectingLegDistanceKm !== null
                  ? ` (${route.firstLegDistanceKm} + ${route.connectingLegDistanceKm} km)`
                  : ''}
              </Badge>
            ) : null}
          </div>
        </div>
      </CardHeader>
      <CardContent className="space-y-2.5">
        {points.length > 0 ? (
          <>
            <div
              ref={containerRef}
              className="h-72 w-full overflow-hidden rounded-lg border border-border bg-secondary/40"
              aria-label={`Route map from ${route.origin.resolvedName} via ${route.transfer.resolvedName} to ${route.destination.resolvedName}`}
            />
            <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-muted-foreground">
              <div className="flex flex-wrap items-center gap-4">
                <span className="inline-flex items-center gap-1.5">
                  <span className="h-1 w-4 rounded-full" style={{ backgroundColor: accentColor }} />
                  Arriving corridor
                </span>
                <span className="inline-flex items-center gap-1.5">
                  <span className="w-4 border-t-2 border-dashed border-slate-700" />
                  Connecting leg
                </span>
                <span className="inline-flex items-center gap-1.5">
                  <span className="h-2.5 w-2.5 rounded-full border border-slate-900 bg-white" />
                  Corridor junction
                </span>
              </div>
              {tilesUnavailable ? (
                <span>Map tiles offline — route geometry plotted from coordinates.</span>
              ) : null}
            </div>
          </>
        ) : (
          <div className="flex h-40 items-center justify-center rounded-lg border border-border bg-secondary/35 text-xs text-muted-foreground">
            Coordinates unavailable for this route.
          </div>
        )}
      </CardContent>
    </Card>
  );
}

export default RouteMapCard;
