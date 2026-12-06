import { useEffect, useRef, useState } from 'react';
import {
  Map as LibreMap,
  Marker,
  NavigationControl,
  setWorkerUrl,
  type MapLayerMouseEvent,
  type StyleSpecification,
} from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url';
import type { MapBounds, MapCluster, SignTypeIcons } from './mapTypes';
import { drawSignLayer, signHitLayer } from './reviewMapSigns';
import { osmDemoLabel, type Location, type NearbySign } from './reviewTypes';

const rasterStyle: StyleSpecification = {
  version: 8,
  sources: {
    basemap: {
      type: 'raster',
      tiles: [
        import.meta.env.VITE_REVIEW_TILE_URL ||
          'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
      ],
      tileSize: 256,
      maxzoom: 19,
      attribution:
        import.meta.env.VITE_REVIEW_TILE_ATTRIBUTION ||
        '<a href="https://www.openstreetmap.org/copyright">© OpenStreetMap</a>',
    },
  },
  layers: [{ id: 'basemap', type: 'raster', source: 'basemap' }],
};

export type MapViewport = { bounds: MapBounds; center: Location; zoom: number };

setWorkerUrl(workerUrl);

export type MapProps = {
  center: Location;
  location?: Location;
  nearby?: NearbySign[];
  icons?: SignTypeIcons;
  clusters?: MapCluster[];
  density?: MapCluster[];
  fitBounds?: MapBounds;
  zoom?: number;
  wider?: boolean;
  onChange?: (location: Location) => void;
  onViewport?: (viewport: MapViewport) => void;
  onSelect?: (sign: NearbySign) => void;
};

// Đổi từ thang 256 px của API sang thang 512 px của camera MapLibre.
const zoomOffset = 1;
const moveDelay = 250;

export function ReviewMap({
  center,
  location,
  nearby,
  icons,
  clusters,
  density,
  fitBounds,
  zoom = 18,
  wider,
  onChange,
  onViewport,
  onSelect,
}: MapProps) {
  const container = useRef<HTMLDivElement>(null);
  const mapRef = useRef<LibreMap | null>(null);
  const pinRef = useRef<Marker | null>(null);
  const change = useRef(onChange);
  const select = useRef(onSelect);
  const visibleSigns = useRef(new Map<string, NearbySign>());
  const loadedIcons = useRef(new Map<string, string>());
  const [unavailable, setUnavailable] = useState(false);
  const editable = !!onChange;
  const selectable = !!onSelect;

  useEffect(() => {
    change.current = onChange;
    select.current = onSelect;
  }, [onChange, onSelect]);

  useEffect(() => {
    if (!container.current) return;
    let map: LibreMap;
    try {
      map = new LibreMap({
        container: container.current,
        style: import.meta.env.VITE_REVIEW_STYLE_URL || rasterStyle,
        minZoom: 2 - zoomOffset,
        maxZoom: 19 - zoomOffset,
        maxPitch: 0,
        dragRotate: false,
        renderWorldCopies: false,
        attributionControl: { compact: false },
        locale: {
          'NavigationControl.ZoomIn': 'Phóng to bản đồ',
          'NavigationControl.ZoomOut': 'Thu nhỏ bản đồ',
          'Map.Title': 'Điều hướng bản đồ',
        },
      });
    } catch {
      setUnavailable(true);
      return;
    }
    map.addControl(new NavigationControl({ showCompass: false }));
    mapRef.current = map;
    return () => {
      pinRef.current?.remove();
      pinRef.current = null;
      loadedIcons.current.clear();
      map.remove();
      mapRef.current = null;
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    if (fitBounds) {
      map?.fitBounds(fitBounds, {
        padding: 40,
        maxZoom: 15 - zoomOffset,
        duration: 0,
      });
    } else {
      map?.jumpTo({
        center: [center.lng, center.lat],
        zoom: zoom - zoomOffset,
      });
    }
  }, [center, fitBounds, zoom]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || !onViewport) return;
    let timer: ReturnType<typeof setTimeout>;
    const cancel = () => clearTimeout(timer);
    const schedule = () => {
      cancel();
      timer = setTimeout(() => {
        const bounds = map.getBounds();
        const { lat, lng } = map.getCenter().wrap();
        onViewport({
          bounds: [
            Math.max(-180, bounds.getWest()),
            bounds.getSouth(),
            Math.min(180, bounds.getEast()),
            bounds.getNorth(),
          ],
          center: { lat, lng },
          zoom: Math.floor(map.getZoom() + zoomOffset),
        });
      }, moveDelay);
    };
    map.on('movestart', cancel);
    map.on('moveend', schedule);
    schedule();
    return () => {
      cancel();
      map.off('movestart', cancel);
      map.off('moveend', schedule);
    };
  }, [onViewport]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || !editable) return;
    const click = map.on('click', ({ lngLat }) => {
      const { lat, lng } = lngLat.wrap();
      change.current?.({ lat, lng });
    });
    return () => click.unsubscribe();
  }, [editable]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    if (!location) {
      pinRef.current?.remove();
      pinRef.current = null;
      return;
    }
    const coordinates: [number, number] = [location.lng, location.lat];
    if (pinRef.current) {
      pinRef.current.setLngLat(coordinates).setDraggable(editable);
      return;
    }
    const marker = new Marker({
      color: '#ad432e',
      className: 'review-map-pin',
      draggable: editable,
    })
      .setLngLat(coordinates)
      .addTo(map);
    marker.getElement().setAttribute('aria-label', 'Ghim vị trí biển');
    marker.on('dragend', () => {
      const { lat, lng } = marker.getLngLat().wrap();
      change.current?.({ lat, lng });
    });
    pinRef.current = marker;
  }, [location?.lat, location?.lng, editable]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    visibleSigns.current = new Map(nearby?.map((sign) => [sign.id, sign]));
    if (!nearby && !map.getLayer(signHitLayer)) return;
    const updateLayer = () =>
      drawSignLayer(map, nearby ?? [], icons, loadedIcons.current);
    if (map.getLayer(signHitLayer) || map.isStyleLoaded()) updateLayer();
    else {
      const paintWhenReady = () => {
        if (map.getLayer(signHitLayer)) return;
        updateLayer();
      };
      const load = map.on('load', paintWhenReady);
      const idle = map.on('idle', paintWhenReady);
      return () => {
        load.unsubscribe();
        idle.unsubscribe();
      };
    }
  }, [nearby, icons]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    const hoveredSign = (event: MapLayerMouseEvent) =>
      visibleSigns.current.get(event.features?.[0]?.properties.id);
    const clearHover = () => {
      map.getCanvas().title = '';
      map.getCanvas().style.cursor = '';
    };
    const hover = map.on('mousemove', signHitLayer, (event) => {
      const sign = hoveredSign(event);
      if (!sign) return;
      map.getCanvas().title =
        sign.source === 'OSM_DEMO'
          ? `${sign.signTypeCode} · ${osmDemoLabel}`
          : sign.signTypeCode;
      if (selectable) map.getCanvas().style.cursor = 'pointer';
    });
    const leave = map.on('mouseleave', signHitLayer, clearHover);
    const click = map.on('click', signHitLayer, (event) => {
      const sign = hoveredSign(event);
      if (sign) select.current?.(sign);
    });
    return () => {
      hover.unsubscribe();
      leave.unsubscribe();
      click.unsubscribe();
      clearHover();
    };
  }, [selectable]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    const markers: Marker[] = [];
    const add = (element: HTMLElement, point: Location, click?: () => void) => {
      if (element instanceof HTMLButtonElement) element.type = 'button';
      if (click)
        element.addEventListener('click', (event) => {
          event.stopPropagation();
          click();
        });
      markers.push(
        new Marker({ element }).setLngLat([point.lng, point.lat]).addTo(map),
      );
    };

    for (const cluster of clusters ?? []) {
      const element = document.createElement('button');
      element.className = 'review-map-cluster';
      element.textContent = String(cluster.count);
      element.setAttribute('aria-label', `Phóng to cụm ${cluster.count} biển`);
      add(element, cluster.location, () =>
        map.easeTo({
          center: [cluster.location.lng, cluster.location.lat],
          zoom: map.getZoom() + 2,
        }),
      );
    }
    const peak =
      density?.reduce((max, cell) => Math.max(max, cell.count), 1) ?? 1;
    for (const cell of density ?? []) {
      const element = document.createElement('span');
      const intensity = Math.sqrt(cell.count / peak);
      const size = 20 + intensity * 32;
      element.className = 'review-map-density';
      element.textContent = String(cell.count);
      element.title = `${cell.count} biển trong ô`;
      element.style.width = element.style.height = `${size}px`;
      element.style.backgroundColor =
        intensity < 0.5 ? '#8fc9a1' : intensity < 0.8 ? '#e5bc63' : '#dc8b79';
      add(element, cell.location);
    }

    return () => markers.forEach((marker) => marker.remove());
  }, [clusters, density]);

  return (
    <div
      className={wider ? 'review-map admin-map' : 'review-map'}
      role="group"
      aria-label={
        density
          ? 'Bản đồ mật độ biển báo'
          : wider
            ? 'Bản đồ quản lý biển báo'
            : editable
              ? 'Bản đồ chỉnh vị trí biển'
              : 'Vị trí biển và các biển đã duyệt lân cận'
      }
    >
      <div className="review-map-canvas" ref={container} hidden={unavailable} />
      {unavailable && <p role="alert">Không thể khởi tạo bản đồ WebGL.</p>}
    </div>
  );
}
