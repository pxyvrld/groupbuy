import { Lock, Plus } from 'lucide-react';
import { useRef, useState, type ReactNode } from 'react';
import { useFieldArray, useFormContext, useWatch } from 'react-hook-form';

import { CATEGORIES, CATEGORY_LABELS } from '../../lib/categories';
import { formatPickupTime, formatPrice } from '../../lib/format';
import { useLocationChoice } from '../../location/LocationContext';
import { reverseGeocodeAddress } from '../../location/geocode';
import { buttonClass } from '../../ui/button';
import { Field, FieldError } from '../../ui/Field';
import { filledInputClass } from '../../ui/inputClasses';
import { ImagePicker } from './ImagePicker';
import { PickupPicker } from './PickupPicker';
import { MAX_TIERS, parseCount, parseLocal, parseMoney, type CampaignFormValues } from './schema';
import type { ImageUpload } from './useImageUpload';
import styles from './CampaignWizard.module.css';

export function StepProduct({ upload }: { upload: ImageUpload }) {
  const { register, formState, control } = useFormContext<CampaignFormValues>();
  const { errors } = formState;
  const image = useWatch({ control, name: 'image' });
  return (
    <div className={styles.fields}>
      <Field
        label="Nazwa produktu"
        error={errors.title?.message}
        hint="Z ilością albo wagą, np. „Miód wielokwiatowy, słoik 900 g”."
      >
        <input className={filledInputClass} type="text" maxLength={150} {...register('title')} />
      </Field>
      <Field label="Kategoria" error={errors.category?.message}>
        <select className={filledInputClass} {...register('category')}>
          <option value="">Wybierz kategorię</option>
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>
              {CATEGORY_LABELS[c]}
            </option>
          ))}
        </select>
      </Field>
      <Field
        label="Opis (opcjonalnie)"
        error={errors.description?.message}
        hint="Skąd pochodzi produkt, czym się wyróżnia, jak go odebrać."
      >
        <textarea className={filledInputClass} rows={5} maxLength={5000} {...register('description')} />
      </Field>
      <ImagePicker image={image} upload={upload} error={errors.image?.message} />
    </div>
  );
}

export function StepTiers() {
  const { register, formState, control } = useFormContext<CampaignFormValues>();
  const { errors } = formState;
  const { fields, append, remove } = useFieldArray({ control, name: 'priceTiers' });
  const basePrice = useWatch({ control, name: 'basePrice' });

  return (
    <div className={styles.fields}>
      <div className={styles.row3}>
        <Field label="Cena bazowa (zł)" error={errors.basePrice?.message}>
          <input
            className={filledInputClass}
            type="text"
            inputMode="decimal"
            placeholder="42,00"
            {...register('basePrice')}
          />
        </Field>
        <Field label="Minimum uczestników" error={errors.minParticipants?.message}>
          <input
            className={filledInputClass}
            type="text"
            inputMode="numeric"
            placeholder="10"
            {...register('minParticipants')}
          />
        </Field>
        <Field label="Limit miejsc" error={errors.maxParticipants?.message}>
          <input
            className={filledInputClass}
            type="text"
            inputMode="numeric"
            placeholder="30"
            {...register('maxParticipants')}
          />
        </Field>
      </div>
      <p className={styles.hint}>
        Bez minimum zbiórka zostanie anulowana po terminie. Limit miejsc to liczba sztuk, które możesz dostarczyć.
      </p>

      <fieldset className={styles.tiers}>
        <legend className={styles.legend}>Progi</legend>
        <div className={styles.tierHead} aria-hidden="true">
          <span>Od liczby osób</span>
          <span>Cena za sztukę (zł)</span>
        </div>

        <div className={styles.tierRow}>
          <input className={filledInputClass} value="1" readOnly tabIndex={-1} aria-label="Cena bazowa od 1 osoby" />
          <input className={filledInputClass} value={basePrice} readOnly tabIndex={-1} aria-label="Cena bazowa" />
          <span className={styles.tierNote}>
            <Lock size={14} aria-hidden="true" />
            cena bazowa
          </span>
        </div>

        {fields.map((field, i) => {
          const rowErrors = errors.priceTiers?.[i];
          const message = rowErrors?.minParticipants?.message ?? rowErrors?.unitPrice?.message;
          return (
            <div key={field.id} className={styles.tierGroup}>
              <div className={styles.tierRow}>
                <input
                  className={filledInputClass}
                  type="text"
                  inputMode="numeric"
                  aria-label={`Próg ${i + 1}: od liczby osób`}
                  aria-invalid={rowErrors?.minParticipants ? true : undefined}
                  {...register(`priceTiers.${i}.minParticipants`)}
                />
                <input
                  className={filledInputClass}
                  type="text"
                  inputMode="decimal"
                  aria-label={`Próg ${i + 1}: cena za sztukę w zł`}
                  aria-invalid={rowErrors?.unitPrice ? true : undefined}
                  {...register(`priceTiers.${i}.unitPrice`)}
                />
                {fields.length > 1 ? (
                  <button
                    type="button"
                    className={buttonClass('secondary', { size: 'small' })}
                    onClick={() => remove(i)}
                  >
                    Usuń
                  </button>
                ) : (
                  <span />
                )}
              </div>
              <FieldError>{message}</FieldError>
              {rowErrors?.minParticipants?.message && rowErrors.unitPrice?.message && (
                <FieldError>{rowErrors.unitPrice.message}</FieldError>
              )}
            </div>
          );
        })}
        <FieldError>{errors.priceTiers?.root?.message ?? errors.priceTiers?.message}</FieldError>

        <button
          type="button"
          className={styles.addTier}
          onClick={() => append({ minParticipants: '', unitPrice: '' })}
          disabled={fields.length >= MAX_TIERS}
        >
          <Plus size={16} aria-hidden="true" />
          Dodaj próg
        </button>
        {fields.length >= MAX_TIERS && <p className={styles.hint}>Kampania może mieć najwyżej {MAX_TIERS} progów.</p>}
      </fieldset>
    </div>
  );
}

type Lookup = 'idle' | 'loading' | 'found' | 'none';

export function StepPickup() {
  const { register, formState, control, setValue, getValues } = useFormContext<CampaignFormValues>();
  const { errors } = formState;
  const { place } = useLocationChoice();
  const lat = useWatch({ control, name: 'pickup.lat' });
  const lng = useWatch({ control, name: 'pickup.lng' });
  const [lookup, setLookup] = useState<Lookup>('idle');
  // The last suggested address: a new click replaces it, but never an address typed by hand.
  const suggested = useRef<string | null>(null);
  const request = useRef(0);

  const onPick = async (pickLat: number, pickLng: number) => {
    setValue('pickup.lat', pickLat, { shouldValidate: true, shouldDirty: true });
    setValue('pickup.lng', pickLng, { shouldDirty: true });
    const current = getValues('pickup.address').trim();
    if (current && current !== suggested.current) {
      return;
    }
    const id = ++request.current;
    setLookup('loading');
    const address = await reverseGeocodeAddress(pickLat, pickLng);
    if (id !== request.current) return;
    if (address && getValues('pickup.address').trim() === current) {
      suggested.current = address;
      setValue('pickup.address', address, { shouldValidate: true, shouldDirty: true });
    }
    setLookup(address ? 'found' : 'none');
  };

  const point = lat !== null && lng !== null ? { lat, lng } : null;

  return (
    <div className={styles.fields}>
      <div className={styles.mapField}>
        <p className={styles.label} id="pickup-map-label">
          Punkt odbioru
        </p>
        <PickupPicker point={point} around={place} onPick={(a, b) => void onPick(a, b)} className={styles.pickMap} />
        <p className={styles.hint}>
          Kliknij na mapie, gdzie uczestnicy odbiorą zamówienie. Adres podpowie OpenStreetMap na podstawie wskazanego
          punktu.
        </p>
        <FieldError>{errors.pickup?.lat?.message}</FieldError>
      </div>

      <Field
        label="Adres punktu odbioru"
        error={errors.pickup?.address?.message}
        hint={
          lookup === 'loading'
            ? 'Szukam adresu…'
            : lookup === 'none'
              ? 'Nie udało się ustalić adresu. Wpisz go sam.'
              : 'Możesz go poprawić, np. dopisać nazwę sklepu.'
        }
      >
        <input
          className={filledInputClass}
          type="text"
          maxLength={255}
          placeholder="ul. Królewska 57, Kraków"
          {...register('pickup.address')}
        />
      </Field>

      <div className={styles.row2}>
        <Field
          label="Koniec zbiórki"
          error={errors.deadline?.message}
          hint="Do tej chwili można dołączać i rezygnować."
        >
          <input
            className={filledInputClass}
            type="datetime-local"
            {...register('deadline', { deps: ['pickupTime'] })}
          />
        </Field>
        <Field label="Odbiór" error={errors.pickupTime?.message} hint="Kiedy uczestnicy odbiorą zamówienie.">
          <input className={filledInputClass} type="datetime-local" {...register('pickupTime')} />
        </Field>
      </div>
    </div>
  );
}

function Row({ label, children, onEdit }: { label: string; children: ReactNode; onEdit: () => void }) {
  return (
    <div className={styles.summaryRow}>
      <dt>{label}</dt>
      <dd>{children}</dd>
      <dd className={styles.summaryEdit}>
        <button
          type="button"
          className={buttonClass('link', { size: 'small' })}
          onClick={onEdit}
          aria-label={`Zmień: ${label}`}
        >
          Zmień
        </button>
      </dd>
    </div>
  );
}

export function StepSummary({ goTo, photo }: { goTo: (step: number) => void; photo: string | null }) {
  const values = useWatch<CampaignFormValues>() as CampaignFormValues;
  const money = (text: string) => {
    const value = parseMoney(text);
    return value === null ? '—' : formatPrice(value);
  };
  const date = (text: string) => {
    const value = parseLocal(text);
    return value ? formatPickupTime(value) : '—';
  };

  return (
    <dl className={styles.summary}>
      <Row label="Produkt" onEdit={() => goTo(0)}>
        <strong>{values.title}</strong>
        {values.category && <> · {CATEGORY_LABELS[values.category]}</>}
      </Row>
      <Row label="Zdjęcie" onEdit={() => goTo(0)}>
        {photo ? <img src={photo} alt="" className={styles.summaryPhoto} /> : 'brak'}
      </Row>
      <Row label="Cena bazowa" onEdit={() => goTo(1)}>
        {money(values.basePrice)}
      </Row>
      <Row label="Progi" onEdit={() => goTo(1)}>
        {values.priceTiers
          .map((t) => `od ${parseCount(t.minParticipants) ?? '?'} osób: ${money(t.unitPrice)}`)
          .join(', ')}
      </Row>
      <Row label="Uczestnicy" onEdit={() => goTo(1)}>
        minimum {values.minParticipants || '—'}, limit {values.maxParticipants || '—'}
      </Row>
      <Row label="Punkt odbioru" onEdit={() => goTo(2)}>
        {values.pickup.address || '—'}
      </Row>
      <Row label="Koniec zbiórki" onEdit={() => goTo(2)}>
        {date(values.deadline)}
      </Row>
      <Row label="Odbiór" onEdit={() => goTo(2)}>
        {date(values.pickupTime)}
      </Row>
    </dl>
  );
}
