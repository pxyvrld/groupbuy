import { describe, expect, it } from 'vitest';

import { ApiError } from '../../api/client';
import { serverFieldErrors } from '../../lib/serverErrors';
import { emptyForm, formFromDetails, previewSummary, toLocalInput, toRequest } from './convert';
import { campaignFormSchema, parseMoney, stepOfField, type CampaignFormValues } from './schema';

const PHOTO = { imageId: 'f3a1', url: '/api/images/f3a1', thumbnailUrl: '/api/images/f3a1/thumb' };
const NOW = new Date(2026, 11, 10, 12, 0);
const schema = campaignFormSchema(() => NOW);

function valid(): CampaignFormValues {
  return {
    title: 'Miód wielokwiatowy, słoik 900 g',
    description: 'Miód z pasieki pod Wieliczką.',
    category: 'FOOD',
    image: null,
    basePrice: '42,00',
    minParticipants: '10',
    maxParticipants: '30',
    priceTiers: [
      { minParticipants: '10', unitPrice: '36,00' },
      { minParticipants: '20', unitPrice: '32' },
    ],
    pickup: { lat: 50.0705, lng: 19.9235, address: 'ul. Królewska 57, Kraków' },
    deadline: '2026-12-17T20:00',
    pickupTime: '2026-12-19T10:00',
  };
}

/** Messages by field path, as react-hook-form gets them. */
function errors(values: CampaignFormValues): Record<string, string> {
  const result = schema.safeParse(values);
  if (result.success) return {};
  const out: Record<string, string> = {};
  for (const issue of result.error.issues) {
    out[issue.path.join('.')] ??= issue.message;
  }
  return out;
}

const withTiers = (...tiers: [string, string][]) => ({
  ...valid(),
  priceTiers: tiers.map(([minParticipants, unitPrice]) => ({ minParticipants, unitPrice })),
});

describe('campaignFormSchema', () => {
  it('accepts a complete campaign', () => {
    expect(errors(valid())).toEqual({});
  });

  describe('product', () => {
    it('needs a title of at most 150 characters, not only spaces', () => {
      expect(errors({ ...valid(), title: '   ' })).toHaveProperty('title', 'Podaj nazwę produktu.');
      expect(errors({ ...valid(), title: 'a'.repeat(150) })).toEqual({});
      expect(errors({ ...valid(), title: 'a'.repeat(151) })).toHaveProperty('title');
    });

    it('needs a category', () => {
      expect(errors({ ...valid(), category: '' })).toHaveProperty('category', 'Wybierz kategorię.');
    });

    it('limits the description to 5000 characters', () => {
      expect(errors({ ...valid(), description: 'a'.repeat(5001) })).toHaveProperty('description');
    });

    it('takes a campaign with or without a photo', () => {
      expect(errors({ ...valid(), image: null })).toEqual({});
      expect(errors({ ...valid(), image: PHOTO })).toEqual({});
    });
  });

  describe('prices and limits', () => {
    it('reads amounts with a comma or a dot, at most 2 decimals and 8 digits', () => {
      expect(parseMoney('42,5')).toBe(42.5);
      expect(parseMoney(' 42.50 ')).toBe(42.5);
      expect(parseMoney('42,505')).toBeNull();
      expect(parseMoney('123456789')).toBeNull();
      expect(parseMoney('12 zł')).toBeNull();
      expect(errors({ ...valid(), basePrice: '42,505' })).toHaveProperty('basePrice');
      expect(errors({ ...valid(), basePrice: '0' })).toHaveProperty('basePrice', 'Kwota musi być większa od zera.');
      expect(errors({ ...valid(), basePrice: '' })).toHaveProperty('basePrice', 'Podaj cenę bazową.');
    });

    it('needs the place limit to be at least the minimum', () => {
      expect(
        errors({
          ...valid(),
          minParticipants: '10',
          maxParticipants: '9',
          priceTiers: [{ minParticipants: '5', unitPrice: '30' }],
        }),
      ).toEqual({
        maxParticipants: 'Limit miejsc nie może być mniejszy niż minimum uczestników.',
      });
      expect(errors({ ...valid(), minParticipants: '0' })).toHaveProperty('minParticipants');
      expect(errors({ ...valid(), minParticipants: '2,5' })).toHaveProperty('minParticipants');
    });

    it('needs 1 to 10 tiers', () => {
      expect(errors({ ...valid(), priceTiers: [] })).toHaveProperty('priceTiers');
      const eleven = Array.from({ length: 11 }, (_, i) => [String(i + 2), String(40 - i)] as [string, string]);
      expect(errors({ ...withTiers(...eleven), maxParticipants: '30' })).toHaveProperty('priceTiers');
      expect(errors({ ...withTiers(...eleven.slice(0, 10)), maxParticipants: '30' })).toEqual({});
    });

    it('needs thresholds strictly ascending', () => {
      expect(errors(withTiers(['20', '36'], ['10', '32']))).toEqual({
        'priceTiers.1.minParticipants': 'Próg musi być większy niż poprzedni (20).',
      });
      expect(errors(withTiers(['10', '36'], ['10', '32']))).toHaveProperty('priceTiers.1.minParticipants');
    });

    it('needs every threshold within the place limit', () => {
      expect(errors(withTiers(['10', '36'], ['31', '32']))).toEqual({
        'priceTiers.1.minParticipants': 'Próg nie może przekraczać limitu miejsc (30).',
      });
      expect(errors(withTiers(['10', '36'], ['30', '32']))).toEqual({});
    });

    it('needs prices strictly descending, with the message of the mockup', () => {
      expect(errors(withTiers(['10', '36'], ['20', '38']))).toEqual({
        'priceTiers.1.unitPrice': 'Cena w kolejnym progu musi być niższa niż w poprzednim (36,00 zł).',
      });
      expect(errors(withTiers(['10', '36'], ['20', '36']))).toHaveProperty('priceTiers.1.unitPrice');
    });

    it('needs every tier price below the base price', () => {
      expect(errors(withTiers(['10', '42']))).toEqual({
        'priceTiers.0.unitPrice': 'Cena progu musi być niższa niż cena bazowa (42,00 zł).',
      });
    });

    it('reports one message per field: the order error before the limit, as the backend', () => {
      // 50 is both not above the previous 60 and over the limit 30: only the order is reported.
      expect(errors(withTiers(['60', '36'], ['50', '45']))).toEqual({
        'priceTiers.0.minParticipants': 'Próg nie może przekraczać limitu miejsc (30).',
        'priceTiers.1.minParticipants': 'Próg musi być większy niż poprzedni (60).',
        'priceTiers.1.unitPrice': 'Cena w kolejnym progu musi być niższa niż w poprzednim (36,00 zł).',
      });
    });

    it('skips comparisons with a tier that is not filled in', () => {
      expect(errors(withTiers(['10', ''], ['20', '32']))).toEqual({
        'priceTiers.0.unitPrice': 'Podaj cenę za sztukę.',
      });
    });
  });

  describe('pickup and dates', () => {
    it('needs a point on the map and an address', () => {
      expect(errors({ ...valid(), pickup: { lat: null, lng: null, address: '' } })).toEqual({
        'pickup.lat': 'Kliknij na mapie, gdzie będzie punkt odbioru.',
        'pickup.address': 'Podaj adres punktu odbioru.',
      });
      expect(errors({ ...valid(), pickup: { ...valid().pickup, address: 'a'.repeat(256) } })).toHaveProperty(
        'pickup.address',
      );
    });

    it('needs the deadline in the future', () => {
      expect(errors({ ...valid(), deadline: toLocalInput(NOW) })).toHaveProperty(
        'deadline',
        'Termin zbiórki musi być w przyszłości.',
      );
      expect(errors({ ...valid(), deadline: '' })).toHaveProperty('deadline');
    });

    it('needs the pickup after the deadline', () => {
      expect(errors({ ...valid(), pickupTime: '2026-12-17T20:00' })).toEqual({
        pickupTime: 'Odbiór musi być później niż koniec zbiórki.',
      });
      expect(errors({ ...valid(), pickupTime: '2026-12-17T20:01' })).toEqual({});
    });
  });
});

describe('toRequest', () => {
  it('converts the checked values to the API body', () => {
    const values = { ...valid(), title: '  Miód  ', description: '  ' };
    expect(toRequest(values)).toEqual({
      title: 'Miód',
      description: null,
      category: 'FOOD',
      imageId: null,
      basePrice: 42,
      minParticipants: 10,
      maxParticipants: 30,
      priceTiers: [
        { minParticipants: 10, unitPrice: 36 },
        { minParticipants: 20, unitPrice: 32 },
      ],
      deadline: new Date(2026, 11, 17, 20, 0).toISOString(),
      pickupTime: new Date(2026, 11, 19, 10, 0).toISOString(),
      pickup: { lat: 50.0705, lng: 19.9235, address: 'ul. Królewska 57, Kraków' },
    });
  });

  it('sends the id of the uploaded photo (D39)', () => {
    expect(toRequest({ ...valid(), image: PHOTO })).toHaveProperty('imageId', 'f3a1');
  });

  it('adds the version only when editing (D05)', () => {
    expect(toRequest(valid(), 3)).toHaveProperty('version', 3);
    expect(toRequest(valid())).not.toHaveProperty('version');
  });

  it('round-trips a campaign through the form', () => {
    const request = toRequest({ ...valid(), image: PHOTO }, 1);
    const { imageId, ...fields } = request;
    expect(imageId).toBe(PHOTO.imageId);
    const details = {
      ...fields,
      image: PHOTO,
      id: 'c1',
      currentUnitPrice: 42,
      nextTier: null,
      participantCount: 0,
      status: 'OPEN' as const,
      organizer: { id: 'u1', displayName: 'Anna' },
      createdAt: NOW.toISOString(),
      version: 1,
      myParticipationStatus: null,
      isOrganizer: true,
      isEditable: true,
    };
    expect(toRequest(formFromDetails(details), 1)).toEqual({ ...request, description: request.description });
  });
});

describe('server errors', () => {
  it('maps API field paths to form paths and to the step that shows them', () => {
    const error = new ApiError({
      status: 400,
      code: 'VALIDATION_ERROR',
      errors: [
        { field: 'priceTiers[1].unitPrice', message: 'musi być niższa niż w poprzednim progu' },
        { field: 'pickup.address', message: 'nie może być puste' },
      ],
    });
    const fields = serverFieldErrors(error);
    expect(fields).toEqual({
      'priceTiers.1.unitPrice': 'musi być niższa niż w poprzednim progu',
      'pickup.address': 'nie może być puste',
    });
    expect(stepOfField('priceTiers.1.unitPrice')).toBe(1);
    expect(stepOfField('pickup.address')).toBe(2);
    expect(stepOfField('title')).toBe(0);
    const photoError = new ApiError({
      status: 400,
      code: 'VALIDATION_ERROR',
      errors: [{ field: 'imageId', message: 'Zdjęcie nie istnieje.' }],
    });
    expect(serverFieldErrors(photoError)).toEqual({ image: 'Zdjęcie nie istnieje.' });
    expect(stepOfField('image')).toBe(0);
    expect(stepOfField('')).toBe(3);
  });
});

describe('previewSummary', () => {
  it('shows a new campaign at the base price, with "?" for prices not filled in', () => {
    const summary = previewSummary(
      {
        ...valid(),
        priceTiers: [
          { minParticipants: '10', unitPrice: '36' },
          { minParticipants: '20', unitPrice: '' },
        ],
      },
      NOW,
    );
    expect(summary.participantCount).toBe(0);
    expect(summary.currentUnitPrice).toBe(42);
    expect(summary.nextTier).toEqual({ minParticipants: 10, unitPrice: 36, participantsNeeded: 10 });
    expect(summary.priceTiers[1]!.unitPrice).toBeNaN();
  });

  it('shows the chosen photo before the server has it', () => {
    expect(previewSummary(valid(), NOW, 'blob:local').image).toEqual({
      imageId: 'preview',
      url: 'blob:local',
      thumbnailUrl: 'blob:local',
    });
    expect(previewSummary({ ...valid(), image: PHOTO }, NOW).image).toEqual(PHOTO);
    expect(previewSummary(valid(), NOW).image).toBeNull();
  });

  it('works on an empty form', () => {
    const summary = previewSummary(emptyForm(NOW), NOW);
    expect(summary.basePrice).toBeNaN();
    expect(summary.priceTiers).toEqual([]);
    expect(summary.nextTier).toBeNull();
  });
});

describe('emptyForm', () => {
  it('suggests a deadline in a week and a pickup two days later', () => {
    const form = emptyForm(NOW);
    expect(form.deadline).toBe('2026-12-17T20:00');
    expect(form.pickupTime).toBe('2026-12-19T10:00');
    expect(errors({ ...valid(), deadline: form.deadline, pickupTime: form.pickupTime })).toEqual({});
  });
});
