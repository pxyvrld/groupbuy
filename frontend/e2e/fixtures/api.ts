import { randomUUID } from 'node:crypto';
import { readFileSync } from 'node:fs';
import path from 'node:path';

import { expect, test, type APIRequestContext, type APIResponse } from '@playwright/test';

import { PICKUP_ADDRESS, type Point } from './geo';

/**
 * Test data through the API (docs/api.md): every test makes its own accounts and campaigns, so the
 * tests do not depend on each other, on their order or on the demo data.
 */

export interface TestUser {
  id: string;
  email: string;
  password: string;
  displayName: string;
  token: string;
}

export type Category = 'FOOD' | 'HOME' | 'GARDEN' | 'BEAUTY' | 'SPORT' | 'ELECTRONICS' | 'OTHER';
export type CampaignStatus = 'OPEN' | 'THRESHOLD_REACHED' | 'CLOSED' | 'COMPLETED' | 'CANCELLED';

export interface CampaignBody {
  title: string;
  description: string | null;
  category: Category;
  imageId: string | null;
  basePrice: number;
  minParticipants: number;
  maxParticipants: number;
  priceTiers: { minParticipants: number; unitPrice: number }[];
  deadline: string;
  pickupTime: string;
  pickup: { lat: number; lng: number; address: string };
}

export interface Campaign extends CampaignBody {
  id: string;
  status: CampaignStatus;
  participantCount: number;
  currentUnitPrice: number;
  version: number;
}

const HOUR = 3_600_000;
export const PASSWORD = 'haslo-e2e-1234';
export const FIXTURES_DIR = path.join(import.meta.dirname);

/** Eight characters that make a title or a name unique within the database. */
export const shortId = () => randomUUID().slice(0, 8);

const auth = (user: TestUser) => ({ Authorization: `Bearer ${user.token}` });

async function ok<T>(response: APIResponse, what: string): Promise<T> {
  if (!response.ok()) {
    throw new Error(`${what}: HTTP ${response.status()} ${await response.text()}`);
  }
  return response.status() === 204 ? (undefined as T) : ((await response.json()) as T);
}

export class Api {
  private readonly request: APIRequestContext;
  /** Default pickup point of new campaigns: the point of the test. */
  private readonly point: Point;

  constructor(request: APIRequestContext, point: Point) {
    this.request = request;
    this.point = point;
  }

  /** A new account (UC01) with a unique e-mail, logged in (UC02). */
  async createUser(displayName = `Tester ${shortId()}`): Promise<TestUser> {
    const email = `e2e-${randomUUID()}@groupbuy.test`;
    const user = await ok<{ id: string }>(
      await this.request.post('/api/auth/register', { data: { email, displayName, password: PASSWORD } }),
      'register',
    );
    const { token } = await ok<{ token: string }>(
      await this.request.post('/api/auth/login', { data: { email, password: PASSWORD } }),
      'login',
    );
    return { id: user.id, email, password: PASSWORD, displayName, token };
  }

  /**
   * The time of the server, from the `Date` header (whole seconds). Deadlines close to now are
   * counted from it, so a clock difference between this machine and the containers does not matter.
   */
  async serverNow(): Promise<number> {
    const response = await this.request.get('/api/campaigns/nearby', { params: { lat: 0, lng: 0, radiusKm: 1 } });
    const date = response.headers()['date'];
    return date ? Date.parse(date) : Date.now();
  }

  /** A valid campaign (UC10): 40 zł, 30 zł from 2 people, minimum 2, limit 10, deadline in 3 days. */
  async createCampaign(organizer: TestUser, overrides: Partial<CampaignBody> = {}): Promise<Campaign> {
    const now = Date.now();
    const body: CampaignBody = {
      title: `Miód testowy ${shortId()}`,
      description: 'Kampania utworzona przez test end-to-end.',
      category: 'FOOD',
      imageId: null,
      basePrice: 40,
      minParticipants: 2,
      maxParticipants: 10,
      priceTiers: [{ minParticipants: 2, unitPrice: 30 }],
      deadline: new Date(now + 72 * HOUR).toISOString(),
      pickupTime: new Date(now + 96 * HOUR).toISOString(),
      pickup: { ...this.point, address: PICKUP_ADDRESS },
      ...overrides,
    };
    return ok<Campaign>(
      await this.request.post('/api/campaigns', { data: body, headers: auth(organizer) }),
      'create campaign',
    );
  }

  async campaign(id: string, user?: TestUser): Promise<Campaign> {
    return ok<Campaign>(
      await this.request.get(`/api/campaigns/${id}`, { headers: user ? auth(user) : {} }),
      'campaign details',
    );
  }

  /** Joins a campaign (UC07). */
  async join(user: TestUser, campaignId: string): Promise<void> {
    await ok(await this.request.post(`/api/campaigns/${campaignId}/participations`, { headers: auth(user) }), 'join');
  }

  /** Sends a photo from `e2e/fixtures` (D39). */
  async uploadImage(user: TestUser, fileName = 'produkt.png'): Promise<{ imageId: string; url: string }> {
    const buffer = readFileSync(path.join(FIXTURES_DIR, fileName));
    return ok(
      await this.request.post('/api/images', {
        headers: auth(user),
        multipart: { file: { name: fileName, mimeType: 'image/png', buffer } },
      }),
      'upload image',
    );
  }

  /** Waits until the campaign has the status, e.g. until the deadline scheduler closes it. */
  async waitForStatus(id: string, status: CampaignStatus, timeout: number): Promise<void> {
    await expect
      .poll(async () => (await this.campaign(id)).status, { timeout, intervals: [2_000], message: `status ${status}` })
      .toBe(status);
  }

  /**
   * A campaign closed by the deadline scheduler (UC16, D10): the deadline 10 s from now (server
   * time), the participants join at once, then the test waits for the scheduler, which runs
   * every 60 s. The wait is recorded as an annotation of the test.
   */
  async closedCampaign(
    organizer: TestUser,
    participants: TestUser[],
    overrides: Partial<CampaignBody> = {},
  ): Promise<Campaign> {
    const now = await this.serverNow();
    const campaign = await this.createCampaign(organizer, {
      deadline: new Date(now + 10_000).toISOString(),
      pickupTime: new Date(now + 24 * HOUR).toISOString(),
      ...overrides,
    });
    for (const participant of participants) {
      await this.join(participant, campaign.id);
    }
    const started = Date.now();
    await this.waitForStatus(campaign.id, 'CLOSED', 100_000);
    test.info().annotations.push({
      type: 'scheduler',
      description: `CLOSED po ${((Date.now() - started) / 1000).toFixed(1)} s czekania`,
    });
    return this.campaign(campaign.id, organizer);
  }
}

/** Deadline and pickup time `hours` from now, for `createCampaign`. */
export function times(deadlineHours: number, pickupHours = deadlineHours + 24) {
  const now = Date.now();
  return {
    deadline: new Date(now + deadlineHours * HOUR).toISOString(),
    pickupTime: new Date(now + pickupHours * HOUR).toISOString(),
  };
}

/** A date as the value of a `datetime-local` input in the browser's time zone (Europe/Warsaw, see the config). */
export function localInput(date: Date): string {
  const parts = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Europe/Warsaw',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(date);
  return parts.replace(' ', 'T');
}
