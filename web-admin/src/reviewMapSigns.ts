import type { FeatureCollection, Point } from 'geojson';
import type { GeoJSONSource, Map as LibreMap } from 'maplibre-gl';
import { normalizedImage } from './domain';
import type { SignTypeIcons } from './mapTypes';
import type { NearbySign } from './reviewTypes';

const sourceId = 'review-signs';
export const signHitLayer = 'review-sign-points';
const symbolLayer = 'review-sign-symbols';
const spriteWidth = 64;
const spriteHeight = 48;

export function drawSignLayer(
  map: LibreMap,
  signs: NearbySign[],
  icons: SignTypeIcons | undefined,
  loadedIcons: Map<string, string>,
) {
  const data: FeatureCollection<Point> = {
    type: 'FeatureCollection',
    features: signs.map(({ id, signTypeCode, location, source }) => ({
      type: 'Feature',
      geometry: {
        type: 'Point',
        coordinates: [location.lng, location.lat],
      },
      properties: {
        id,
        sprite: 'sign-code-' + signTypeCode,
        osm: source === 'OSM_DEMO',
      },
    })),
  };

  for (const code of new Set(signs.map(({ signTypeCode }) => signTypeCode))) {
    const url = normalizedImage(icons?.get(code) ?? undefined);
    if (loadedIcons.get(code) === url) continue;
    loadedIcons.set(code, url);
    const sprite = 'sign-code-' + code;
    drawSprite(map, sprite, code);
    if (!url) continue;
    const image = new Image();
    image.crossOrigin = 'anonymous';
    image.addEventListener(
      'load',
      () => {
        if (loadedIcons.get(code) === url && map.hasImage(sprite)) {
          drawSprite(map, sprite, code, image);
        }
      },
      { once: true },
    );
    image.src = url;
  }

  const source = map.getSource<GeoJSONSource>(sourceId);
  if (source) {
    source.setData(data);
    return;
  }

  map.addSource(sourceId, { type: 'geojson', data });
  map.addLayer({
    id: signHitLayer,
    type: 'circle',
    source: sourceId,
    paint: {
      'circle-radius': 12,
      'circle-color': ['case', ['get', 'osm'], '#eee9ff', '#f3f4f5'],
      'circle-stroke-color': ['case', ['get', 'osm'], '#6755ad', '#b8bec4'],
      'circle-stroke-width': 1.5,
    },
  });
  map.addLayer({
    id: symbolLayer,
    type: 'symbol',
    source: sourceId,
    layout: {
      'icon-image': ['get', 'sprite'],
      'icon-allow-overlap': true,
      'icon-ignore-placement': true,
    },
  });
}

function drawSprite(
  map: LibreMap,
  sprite: string,
  code: string,
  image?: HTMLImageElement,
) {
  const canvas = document.createElement('canvas');
  canvas.width = spriteWidth;
  canvas.height = spriteHeight;
  const context = canvas.getContext('2d');
  if (!context) return;

  if (image) {
    const scale = 40 / Math.max(image.naturalWidth, image.naturalHeight);
    const width = image.naturalWidth * scale;
    const height = image.naturalHeight * scale;
    context.drawImage(
      image,
      (spriteWidth - width) / 2,
      (spriteHeight - height) / 2,
      width,
      height,
    );
  } else {
    context.fillStyle = '#20342d';
    context.font = 'bold 15px system-ui';
    context.textAlign = 'center';
    context.textBaseline = 'middle';
    context.fillText(code, spriteWidth / 2, spriteHeight / 2, spriteWidth - 4);
  }
  const pixels = context.getImageData(0, 0, spriteWidth, spriteHeight);
  if (map.hasImage(sprite)) map.updateImage(sprite, pixels);
  else map.addImage(sprite, pixels, { pixelRatio: 2 });
}
