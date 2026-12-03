import { lazy, Suspense } from 'react';
import { Loading } from './components';
import type { MapProps } from './reviewMap';

const MapContent = lazy(() =>
  import('./reviewMap').then(({ ReviewMap }) => ({ default: ReviewMap })),
);

export function ReviewMap(props: MapProps) {
  return (
    <Suspense
      fallback={
        <div className={props.wider ? 'review-map admin-map' : 'review-map'}>
          <div className="review-map-canvas">
            <Loading />
          </div>
        </div>
      }
    >
      <MapContent {...props} />
    </Suspense>
  );
}
