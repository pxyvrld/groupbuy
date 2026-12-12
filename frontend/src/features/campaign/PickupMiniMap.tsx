import { MapContainer, Marker, TileLayer } from 'react-leaflet';

import type { Pickup } from '../../api/types';
import { ATTRIBUTION, MAX_ZOOM, TILE_URL } from '../../map/config';
import mapStyles from '../../map/Map.module.css';
import { MapName } from '../../map/MapName';
import { pointIcon } from '../../map/pointIcon';

/** The pickup point on a small map that does not move (details page). */
export function PickupMiniMap({ pickup, className }: { pickup: Pickup; className?: string }) {
  return (
    <div className={className ? `${mapStyles.wrap} ${className}` : mapStyles.wrap}>
      <MapContainer
        center={[pickup.lat, pickup.lng]}
        zoom={16}
        zoomControl={false}
        dragging={false}
        scrollWheelZoom={false}
        doubleClickZoom={false}
        touchZoom={false}
        boxZoom={false}
        keyboard={false}
        className={mapStyles.map}
      >
        <MapName label={`Mapa punktu odbioru: ${pickup.address}`} />
        <TileLayer url={TILE_URL} attribution={ATTRIBUTION} maxZoom={MAX_ZOOM} />
        <Marker position={[pickup.lat, pickup.lng]} icon={pointIcon} interactive={false} keyboard={false} />
      </MapContainer>
    </div>
  );
}
