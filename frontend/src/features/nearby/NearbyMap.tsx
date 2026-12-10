import L from 'leaflet';
import { CircleDashed, LocateFixed, MapPin, Minus, Plus, X } from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';
import { Circle, MapContainer, Marker, Popup, TileLayer, useMap, useMapEvents } from 'react-leaflet';
import { Link } from 'react-router';

import type { CampaignSummary } from '../../api/types';
import { formatDistance, formatPickupTime, formatPrice, formatRadius, plural } from '../../lib/format';
import { groupOverlapping } from '../../lib/overlap';
import { usePrefersReducedMotion } from '../../lib/useMediaQuery';
import type { Place } from '../../location/storage';
import styles from './NearbyMap.module.css';

/** Kraków, Rynek Główny: the view before the first choice of location. */
const DEFAULT_CENTER: L.LatLngTuple = [50.0614, 19.9366];
const DEFAULT_ZOOM = 12;

const TILE_URL = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
const ATTRIBUTION = '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>';

const escapeHtml = (text: string) =>
  text.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);

type PinState = 'idle' | 'hover' | 'selected';

// One icon per label and state: a new icon object would rebuild the marker's element on every
// render and drop keyboard focus from it.
const pinIcons = new Map<string, L.DivIcon>();

function pinIcon(label: string, state: PinState): L.DivIcon {
  const key = `${state}|${label}`;
  let icon = pinIcons.get(key);
  if (!icon) {
    const stateClass = state === 'selected' ? styles.pinSelected : state === 'hover' ? styles.pinHover : '';
    icon = L.divIcon({
      className: styles.pinAnchor,
      html: `<span class="${styles.pin} ${stateClass}">${escapeHtml(label)}</span>`,
      iconSize: [0, 0],
    });
    pinIcons.set(key, icon);
  }
  return icon;
}

// A group of pins that would cover each other: the lowest price and how many campaigns it holds.
const groupIcons = new Map<string, L.DivIcon>();

function groupIcon(label: string, count: number, hovered: boolean): L.DivIcon {
  const key = `${hovered}|${count}|${label}`;
  let icon = groupIcons.get(key);
  if (!icon) {
    icon = L.divIcon({
      className: styles.pinAnchor,
      html:
        `<span class="${styles.pin} ${styles.pinGroup} ${hovered ? styles.pinHover : ''}">` +
        `od ${escapeHtml(label)}<span class="${styles.pinCount}">${count}</span></span>`,
      iconSize: [0, 0],
    });
    groupIcons.set(key, icon);
  }
  return icon;
}

/** Size of a price label in pixels: closer pins are shown as one group. */
const PIN_BOX = { width: 72, height: 34 };
/**
 * Room around a zoomed-in group: the zoom buttons take the right edge, and on the phone the
 * location bar and the Mapa/Lista switch cover the top of the map.
 */
const GROUP_PADDING: L.FitBoundsOptions = { paddingTopLeft: [64, 160], paddingBottomRight: [96, 64] };
/** From this zoom on every pin is shown on its own (pickup points in one building stay apart). */
const GROUP_MAX_ZOOM = 16;

const centerIcon = L.divIcon({
  className: styles.pinAnchor,
  html: `<span class="${styles.centerDot}"></span>`,
  iconSize: [0, 0],
});

function radiusBounds(place: Place, radiusKm: number): L.LatLngBounds {
  return L.latLng(place.lat, place.lng).toBounds(radiusKm * 2000);
}

/**
 * Fits the radius circle whenever the place or the radius changes, and when a hidden map is shown
 * again (phone map/list switch): Leaflet measures its container only once, so it measures again first.
 */
function FitToRadius({ place, radiusKm, visible }: { place: Place | null; radiusKm: number; visible: boolean }) {
  const map = useMap();
  const reduceMotion = usePrefersReducedMotion();
  useEffect(() => {
    if (!visible) return;
    map.invalidateSize();
    if (place) {
      map.fitBounds(radiusBounds(place, radiusKm), { padding: [32, 32], animate: !reduceMotion });
    }
    // Only a new place, radius or showing the map moves it; the motion setting alone does not.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [map, place?.lat, place?.lng, radiusKm, visible]);
  return null;
}

/** Brings a campaign selected on the list into view, without moving the map if it is visible. */
function RevealSelected({ campaign }: { campaign: CampaignSummary | null }) {
  const map = useMap();
  const reduceMotion = usePrefersReducedMotion();
  useEffect(() => {
    if (!campaign) return;
    const point = L.latLng(campaign.pickup.lat, campaign.pickup.lng);
    if (!map.getBounds().pad(-0.1).contains(point)) {
      map.panTo(point, { animate: !reduceMotion });
    }
  }, [map, campaign, reduceMotion]);
  return null;
}

function MapClicks({ picking, onPick, onBackground }: { picking: boolean; onPick: (lat: number, lng: number) => void; onBackground: () => void }) {
  const map = useMapEvents({
    click(e) {
      if (picking) {
        onPick(e.latlng.lat, e.latlng.lng);
      } else {
        onBackground();
      }
    },
  });
  useEffect(() => {
    map.getContainer().classList.toggle(styles.picking!, picking);
  }, [map, picking]);
  return null;
}

function Controls({ place, radiusKm }: { place: Place | null; radiusKm: number }) {
  const map = useMap();
  const reduceMotion = usePrefersReducedMotion();
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    // Clicks and scrolls on the controls must not reach the map (no pick, no zoom).
    if (ref.current) {
      L.DomEvent.disableClickPropagation(ref.current);
      L.DomEvent.disableScrollPropagation(ref.current);
    }
  }, []);

  return (
    <div ref={ref} className={styles.controls}>
      <button type="button" className={styles.control} onClick={() => map.zoomIn()} aria-label="Przybliż">
        <Plus size={20} aria-hidden="true" />
      </button>
      <button type="button" className={styles.control} onClick={() => map.zoomOut()} aria-label="Oddal">
        <Minus size={20} aria-hidden="true" />
      </button>
      <button
        type="button"
        className={styles.control}
        disabled={!place}
        onClick={() => place && map.fitBounds(radiusBounds(place, radiusKm), { padding: [32, 32], animate: !reduceMotion })}
        aria-label="Pokaż cały promień wyszukiwania"
        title="Pokaż cały promień"
      >
        <LocateFixed size={20} aria-hidden="true" />
      </button>
    </div>
  );
}

/**
 * Popup of the selected campaign. It belongs to the selection: Leaflet's own closing (close button,
 * map click, autoClose) is off, and closing it clears the selection.
 */
function SelectedPopup({ campaign, onClose }: { campaign: CampaignSummary; onClose: () => void }) {
  return (
    <Popup
      key={campaign.id}
      position={[campaign.pickup.lat, campaign.pickup.lng]}
      offset={[0, -18]}
      maxWidth={340}
      minWidth={280}
      closeButton={false}
      closeOnClick={false}
      closeOnEscapeKey={false}
      autoClose={false}
    >
      <div className={styles.popup}>
        <button type="button" className={styles.popupClose} onClick={onClose} aria-label="Zamknij podgląd kampanii">
          <X size={18} aria-hidden="true" />
        </button>
        <p className={styles.popupEyebrow}>Punkt odbioru</p>
        <h3 className={styles.popupTitle}>{campaign.title}</h3>
        <p className={styles.popupAddress}>
          <MapPin size={18} aria-hidden="true" />
          {campaign.pickup.address}
        </p>
        <p className={styles.popupMuted}>Odbiór: {formatPickupTime(campaign.pickupTime)}</p>
        <p className={styles.popupRow}>
          <span className={styles.payment}>Płatność przy odbiorze</span>
          {campaign.distanceKm !== null && (
            <span className={styles.popupMuted}>{formatDistance(campaign.distanceKm)} od Ciebie</span>
          )}
        </p>
        <Link to={`/campaign/${campaign.id}`} className={styles.popupButton}>
          Zobacz szczegóły
        </Link>
      </div>
    </Popup>
  );
}

interface MarkersProps {
  campaigns: CampaignSummary[];
  selectedId: string | null;
  hoveredId: string | null;
  onSelect: (id: string) => void;
}

/**
 * Price pins. Pins that would cover each other at the current zoom become one group pin
 * ("od 34 zł" and the number of campaigns); a click zooms in on the group. The selected campaign
 * always has its own pin.
 */
function PriceMarkers({ campaigns, selectedId, hoveredId, onSelect }: MarkersProps) {
  const map = useMap();
  const reducedMotion = usePrefersReducedMotion();
  const [zoom, setZoom] = useState(() => map.getZoom());
  useMapEvents({ zoomend: () => setZoom(map.getZoom()) });

  const groups = useMemo(() => {
    const others = campaigns.filter((c) => c.id !== selectedId);
    if (zoom >= GROUP_MAX_ZOOM) {
      return others.map((c) => [c]);
    }
    return groupOverlapping(others, (c) => map.project([c.pickup.lat, c.pickup.lng], zoom), PIN_BOX);
  }, [campaigns, selectedId, zoom, map]);

  const selected = campaigns.find((c) => c.id === selectedId);

  return (
    <>
      {groups.map((group) => {
        const [first] = group;
        if (!first) {
          return null;
        }
        if (group.length === 1) {
          const state = first.id === hoveredId ? 'hover' : 'idle';
          return (
            <Marker
              key={first.id}
              position={[first.pickup.lat, first.pickup.lng]}
              icon={pinIcon(formatPrice(first.currentUnitPrice), state)}
              zIndexOffset={state === 'hover' ? 500 : 0}
              title={first.title}
              eventHandlers={{ click: () => onSelect(first.id) }}
            />
          );
        }
        const lat = group.reduce((sum, c) => sum + c.pickup.lat, 0) / group.length;
        const lng = group.reduce((sum, c) => sum + c.pickup.lng, 0) / group.length;
        const lowest = Math.min(...group.map((c) => c.currentUnitPrice));
        const hovered = group.some((c) => c.id === hoveredId);
        return (
          <Marker
            key={group.map((c) => c.id).join()}
            position={[lat, lng]}
            icon={groupIcon(formatPrice(lowest), group.length, hovered)}
            zIndexOffset={hovered ? 500 : 100}
            title={`${group.length} ${plural(group.length, 'kampania', 'kampanie', 'kampanii')} w tym miejscu. Przybliż, aby zobaczyć ceny.`}
            eventHandlers={{
              click: () =>
                map.fitBounds(
                  L.latLngBounds(group.map((c) => [c.pickup.lat, c.pickup.lng] as L.LatLngTuple)),
                  { ...GROUP_PADDING, maxZoom: GROUP_MAX_ZOOM, animate: !reducedMotion },
                ),
            }}
          />
        );
      })}

      {selected && (
        <Marker
          key={selected.id}
          position={[selected.pickup.lat, selected.pickup.lng]}
          icon={pinIcon(formatPrice(selected.currentUnitPrice), 'selected')}
          zIndexOffset={1000}
          title={selected.title}
          eventHandlers={{ click: () => onSelect(selected.id) }}
        />
      )}
    </>
  );
}

interface Props {
  place: Place | null;
  radiusKm: number;
  campaigns: CampaignSummary[];
  selectedId: string | null;
  hoveredId: string | null;
  onSelect: (id: string | null) => void;
  picking: boolean;
  onPick: (lat: number, lng: number) => void;
  onCancelPick: () => void;
  /** Popup on the map (desktop); on the phone the selected card is shown under the map instead. */
  showPopup: boolean;
  visible: boolean;
  /** Where the selection came from: a selection made on the list moves the map to the pin. */
  selectedFromList: boolean;
}

export function NearbyMap({
  place,
  radiusKm,
  campaigns,
  selectedId,
  hoveredId,
  onSelect,
  picking,
  onPick,
  onCancelPick,
  showPopup,
  visible,
  selectedFromList,
}: Props) {
  const selected = campaigns.find((c) => c.id === selectedId) ?? null;

  const center = useMemo<L.LatLngTuple>(() => (place ? [place.lat, place.lng] : DEFAULT_CENTER), [place]);

  return (
    <div className={styles.wrap}>
      <MapContainer
        center={center}
        zoom={DEFAULT_ZOOM}
        zoomControl={false}
        zoomSnap={0.25}
        className={styles.map}
        aria-label="Mapa kampanii w okolicy"
      >
        <TileLayer url={TILE_URL} attribution={ATTRIBUTION} maxZoom={19} />
        <FitToRadius place={place} radiusKm={radiusKm} visible={visible} />
        <RevealSelected campaign={selectedFromList ? selected : null} />
        <MapClicks picking={picking} onPick={onPick} onBackground={() => onSelect(null)} />
        <Controls place={place} radiusKm={radiusKm} />

        {place && (
          <>
            <Circle
              center={[place.lat, place.lng]}
              radius={radiusKm * 1000}
              interactive={false}
              className={styles.radius}
            />
            <Marker position={[place.lat, place.lng]} icon={centerIcon} interactive={false} keyboard={false} />
          </>
        )}

        <PriceMarkers campaigns={campaigns} selectedId={selectedId} hoveredId={hoveredId} onSelect={onSelect} />

        {showPopup && selected && (
          <SelectedPopup campaign={selected} onClose={() => onSelect(null)} />
        )}
      </MapContainer>

      {picking && (
        <div className={styles.pickBanner} role="status">
          <span>Kliknij na mapie, aby wybrać punkt</span>
          <button type="button" className={styles.pickCancel} onClick={onCancelPick}>
            Anuluj
          </button>
        </div>
      )}

      {place && (
        <p className={styles.radiusChip}>
          <CircleDashed size={20} aria-hidden="true" />
          Promień <strong>{formatRadius(radiusKm)}</strong> od wybranej lokalizacji
        </p>
      )}
    </div>
  );
}
