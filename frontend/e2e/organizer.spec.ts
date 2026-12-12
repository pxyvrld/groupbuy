import { expect, test } from './fixtures/test';

/** A campaign closed by the deadline scheduler takes up to about a minute (see Api.closedCampaign). */
const SCHEDULER_TIMEOUT = 150_000;

test.describe('UC13 Anuluj kampanię', () => {
  test('the organizer cancels a campaign and it leaves the search', async ({ page, api, signIn }) => {
    const organizer = await api.createUser();
    const campaign = await api.createCampaign(organizer);
    await api.join(await api.createUser(), campaign.id);

    await signIn(organizer, '/campaigns?view=list');
    await expect(page.getByRole('link', { name: campaign.title })).toBeVisible();
    await page.goto(`/campaign/${campaign.id}`);

    await page.getByRole('button', { name: 'Anuluj kampanię' }).click();
    const dialog = page.getByRole('dialog', { name: 'Anulować kampanię?' });
    await expect(dialog.getByText('Uczestnicy (1 osoba) zobaczą, że została anulowana.', { exact: false })).toBeVisible();
    await dialog.getByRole('button', { name: 'Anuluj kampanię' }).click();

    await expect(dialog).toBeHidden();
    await expect(page.getByText('Kampania anulowana', { exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Anuluj kampanię' })).toBeHidden();

    await page.goto('/campaigns?view=list');
    await expect(page.getByText('W promieniu 5 km nikt jeszcze nie zbiera')).toBeVisible();
    await expect(page.getByRole('link', { name: campaign.title })).toBeHidden();
  });
});

test.describe('UC14 Przeglądaj uczestników, UC15 Oznacz odbiór, UC17 Zakończ kampanię', () => {
  test('after the deadline the organizer marks a pickup and completes the campaign', async ({ page, api, signIn }) => {
    test.setTimeout(SCHEDULER_TIMEOUT);
    const organizer = await api.createUser();
    const ala = await api.createUser('Ala Odbiorczyni');
    const bartek = await api.createUser('Bartek Odbiorca');
    const campaign = await api.closedCampaign(organizer, [ala, bartek]);

    await signIn(organizer, `/dashboard?tab=organizing&campaign=${campaign.id}`);
    await expect(page.getByRole('tab', { name: /Organizuję/ })).toHaveAttribute('aria-selected', 'true');
    const panel = page.getByRole('region', { name: campaign.title });
    await expect(panel.getByText('Kampanię możesz zakończyć, nawet jeśli nie wszyscy odebrali zamówienie.')).toBeVisible();

    // UC14: both participants, oldest first, still to pick up.
    const rows = panel.getByRole('row');
    const alaRow = rows.filter({ has: page.getByRole('rowheader', { name: 'Ala Odbiorczyni' }) });
    const bartekRow = rows.filter({ has: page.getByRole('rowheader', { name: 'Bartek Odbiorca' }) });
    await expect(alaRow.getByText('Aktywne')).toBeVisible();
    await expect(bartekRow.getByText('Aktywne')).toBeVisible();
    await expect(panel.getByRole('definition').filter({ hasText: /^0\/2$/ })).toBeVisible();

    // UC15: Ala picks up her order.
    await panel.getByRole('button', { name: 'Oznacz odbiór: Ala Odbiorczyni' }).click();
    await expect(alaRow.getByText('Odebrane')).toBeVisible();
    await expect(alaRow.getByRole('button')).toHaveCount(0);
    await expect(panel.getByRole('definition').filter({ hasText: /^1\/2$/ })).toBeVisible();

    // UC17: completed although Bartek has not picked up yet.
    await panel.getByRole('button', { name: 'Zakończ kampanię' }).click();
    const dialog = page.getByRole('dialog', { name: 'Zakończyć kampanię?' });
    await dialog.getByRole('button', { name: 'Zakończ kampanię' }).click();
    await expect(dialog).toBeHidden();

    await expect(panel.getByText('Kampania zrealizowana.')).toBeVisible();
    await expect(panel.getByRole('button', { name: 'Oznacz odbiór: Bartek Odbiorca' })).toBeHidden();
    await expect(page.getByRole('button', { name: new RegExp(campaign.title) }).getByText('Zrealizowana')).toBeVisible();
    expect((await api.campaign(campaign.id)).status).toBe('COMPLETED');
  });
});

test.describe('Licznik oszczędności (D38)', () => {
  test('a participant of a closed campaign sees what buying together saved', async ({ page, api, signIn }) => {
    test.setTimeout(SCHEDULER_TIMEOUT);
    const organizer = await api.createUser();
    const other = await api.createUser();
    const user = await api.createUser();

    // Nothing saved yet: no counter.
    await signIn(user, '/dashboard');
    await expect(page.getByText('Nie bierzesz jeszcze udziału w żadnej kampanii')).toBeVisible();
    await expect(page.getByText('Twoja oszczędność', { exact: false })).toBeHidden();

    // 40 zł, 30 zł from 2 people: two participants save 10 zł each.
    const campaign = await api.closedCampaign(organizer, [other, user]);

    await page.reload();
    await expect(page.getByText(/^Twoja oszczędność:\s*10\s*zł\s+w 1 zakończonej kampanii$/)).toBeVisible();
    const item = page.getByRole('listitem').filter({ has: page.getByRole('link', { name: campaign.title }) });
    await expect(item.getByText('Zbiórka zamknięta', { exact: true })).toBeVisible();

    await item.getByRole('link', { name: campaign.title }).click();
    await expect(page.getByText('Cena końcowa')).toBeVisible();
    await expect(page.getByText('Zbiórka zamknięta, czas na odbiór')).toBeVisible();
  });
});
