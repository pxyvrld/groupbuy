import { PICKUP_ADDRESS } from './fixtures/geo';
import { expect, test } from './fixtures/test';

const occupied = (count: number, max: number) => new RegExp(`^${count} z ${max}\\s+miejsc zajętych$`);

test.describe('UC06 Wyświetl szczegóły kampanii', () => {
  test('a guest sees the details, "Dołącz" asks to log in and comes back to join', async ({ page, api }) => {
    const organizer = await api.createUser('Organizatorka E2E');
    const campaign = await api.createCampaign(organizer);
    const user = await api.createUser();

    await page.goto(`/campaign/${campaign.id}`);
    await expect(page.getByRole('heading', { level: 1, name: campaign.title })).toBeVisible();
    await expect(page.getByText('Organizator: Organizatorka E2E')).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Progi cenowe' })).toBeVisible();
    await expect(page.getByText(occupied(0, 10))).toBeVisible();
    const pickup = page.getByRole('region', { name: 'Punkt odbioru' });
    await expect(pickup.getByText(PICKUP_ADDRESS)).toBeVisible();
    await expect(page.getByText('Zaloguj się, żeby dołączyć.', { exact: false })).toBeVisible();

    await page.getByRole('button', { name: 'Dołącz do kampanii' }).click();
    await expect(page).toHaveURL(/\/login$/);
    await page.getByLabel('E-mail', { exact: true }).fill(user.email);
    await page.getByLabel('Hasło', { exact: true }).fill(user.password);
    await page.getByRole('button', { name: 'Zaloguj się' }).click();

    // Back on the campaign, now with the action of a logged-in user.
    await expect(page).toHaveURL(new RegExp(`/campaign/${campaign.id}$`));
    await expect(page.getByText('Zaloguj się, żeby dołączyć.', { exact: false })).toBeHidden();
    await page.getByRole('button', { name: 'Dołącz do kampanii' }).click();
    await expect(page.getByRole('heading', { name: 'Jesteś pierwszą osobą w tej kampanii' })).toBeVisible();
  });
});

test.describe('UC07 Dołącz do kampanii, UC08 Zrezygnuj z udziału', () => {
  test('joins, sees the panel after joining, resigns and joins again', async ({ page, api, signIn }) => {
    const organizer = await api.createUser();
    const campaign = await api.createCampaign(organizer);
    const other = await api.createUser();
    await api.join(other, campaign.id);
    const user = await api.createUser();

    await signIn(user, `/campaign/${campaign.id}`);
    await expect(page.getByText(occupied(1, 10))).toBeVisible();

    // UC07: the second person reaches the minimum and the first tier (30 zł).
    await page.getByRole('button', { name: 'Dołącz do kampanii' }).click();
    const joined = page.getByRole('heading', { name: 'Jesteś 2. osobą w tej kampanii' });
    await expect(joined).toBeVisible();
    await expect(joined).toBeFocused();
    await expect(page.getByText('Masz najniższą cenę w tej kampanii: 30 zł.')).toBeVisible();
    await page.getByRole('button', { name: 'Gotowe' }).click();

    await expect(page.getByText('Bierzesz udział')).toBeVisible();
    await expect(page.getByText(occupied(2, 10))).toBeVisible();
    await expect(page.getByText('Próg minimalny osiągnięty')).toBeVisible();

    // UC08: resigning frees the place and the minimum is missing again.
    await page.getByRole('button', { name: 'Zrezygnuj' }).click();
    await expect(page.getByText('Zrezygnowano z udziału. Możesz dołączyć ponownie do końca zbiórki.')).toBeVisible();
    await expect(page.getByText(occupied(1, 10))).toBeVisible();
    await expect(page.getByText('Próg minimalny osiągnięty')).toBeHidden();

    // Joining again reactivates the same participation (D06).
    await page.getByRole('button', { name: 'Dołącz do kampanii' }).click();
    await expect(page.getByRole('heading', { name: 'Jesteś 2. osobą w tej kampanii' })).toBeVisible();
    await page.getByRole('button', { name: 'Gotowe' }).click();
    await expect(page.getByText(occupied(2, 10))).toBeVisible();

    // UC09: the participation is on "Biorę udział", active.
    await page.goto('/dashboard');
    await expect(page.getByRole('tab', { name: /Biorę udział/ })).toHaveAttribute('aria-selected', 'true');
    const item = page.getByRole('listitem').filter({ has: page.getByRole('link', { name: campaign.title }) });
    await expect(item).toHaveCount(1);
    await expect(item.getByText('Aktywne', { exact: true })).toBeVisible();
  });
});
