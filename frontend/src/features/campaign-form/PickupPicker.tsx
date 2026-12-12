import L from 'leaflet';
import { Crosshair } from 'lucide-react';
import { useEffect } from 'react';
import { MapContainer, Marker, TileLayer, useMap, useMapEvents } from 'react-leaflet';

import { ATTRIBUTION, DEFAULT_CENTER, MAX_ZOOM, TILE_URL } from '../../map/config';
import { MapControls } from '../../map/MapControls';
import mapStyles from '../../map/Map.module.css';
import { MapName } from '../../map/MapName';
import { pointIcon } from '../../map/pointIcon';

interface Props {
  point: { lat: number; lng: number } | null;
  /** Where to look before a point is set: the user's chosen location, if any. */
  around: { lat: number; lng: number } | null;
  onPick: (lat: number, lng: number) => void;
  className?: string;
}

function Clicks({ onPick }: { onPick: Props['onPick'] }) {
  const map = useMapEvents({ click: (e) => onPick(e.latlng.lat, e.latlng.lng) });
  useEffect(() => {
    map.getContainer().classList.add(mapStyles.picking!);
  }, [map]);
  return null;
}

/** Keyboard users move the map with the arrows and set the point in its centre. */
function CenterButton({ onPick }: { onPick: Props['onPick'] }) {
  const map = useMap();
  return (
    <button
      type="button"
      className={mapStyles.control}
      onClick={() => {
        const c = map.getCenter();
        onPick(c.lat, c.lng);
      }}
      aria-label="Ustaw punkt odbioru w środku mapy"
      title="Ustaw punkt w środku mapy"
    >
      <Crosshair size={20} aria-hidden="true" />
    </button>
  );
}

/** Pickup point on the map (UC11): a click sets it, the pin shows it. */
export function PickupPicker({ point, around, onPick, className }: Props) {
  const start = point ?? around;
  const center: L.LatLngTuple = start ? [start.lat, start.lng] : DEFAULT_CENTER;

  return (
    <div className={className ? `${mapStyles.wrap} ${className}` : mapStyles.wrap}>
      <MapContainer
        center={center}
        zoom={point ? 16 : 14}
        zoomControl={false}
        zoomSnap={0.5}
        className={mapStyles.map}
      >
        <MapName label="Mapa: wybór punktu odbioru" />
        <TileLayer url={TILE_URL} attribution={ATTRIBUTION} maxZoom={MAX_ZOOM} />
        <Clicks onPick={onPick} />
        <MapControls>
          <CenterButton onPick={onPick} />
        </MapControls>
        {point && <Marker position={[point.lat, point.lng]} icon={pointIcon} interactive={false} keyboard={false} />}
      </MapContainer>
    </div>
  );
}
