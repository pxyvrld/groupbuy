import { describe, expect, it } from 'vitest';

import { joinedMessage } from './joined';

const plain = (text: string) => text.replace(/\s/gu, ' ');

// Coffee: base 129 zł, minimum 6, from 6 people 115 zł, from 12 people 99 zł.
const coffee = {
  minParticipants: 6,
  basePrice: 129,
  priceTiers: [
    { minParticipants: 6, unitPrice: 115 },
    { minParticipants: 12, unitPrice: 99 },
  ],
};

describe('joinedMessage', () => {
  it('names the place and the next price', () => {
    const message = joinedMessage({ ...coffee, participantCount: 7 });
    expect(message.title).toBe('Jesteś 7. osobą w tej kampanii');
    expect(plain(message.detail)).toBe('Cena teraz: 115 zł. Jeszcze 5 osób i cena spadnie do 99 zł dla wszystkich.');
  });

  it('says "pierwszą" for the first person', () => {
    expect(joinedMessage({ ...coffee, minParticipants: 1, participantCount: 1 }).title).toBe(
      'Jesteś pierwszą osobą w tej kampanii',
    );
  });

  it('counts to the minimum when it comes before the next tier', () => {
    const message = joinedMessage({ ...coffee, minParticipants: 4, participantCount: 3 });
    expect(message.detail).toBe(
      'Do minimum brakuje 1 osoby. Jeśli tylu się nie zbierze do końca zbiórki, zakup się nie odbędzie i nic nie płacisz.',
    );
    expect(joinedMessage({ ...coffee, minParticipants: 8, participantCount: 3 }).detail).toMatch(
      /^Do minimum brakuje 5 osób\./u,
    );
  });

  it('with the minimum at the first tier tells the price that comes with it', () => {
    expect(plain(joinedMessage({ ...coffee, participantCount: 4 }).detail)).toBe(
      'Cena teraz: 129 zł. Jeszcze 2 osoby i cena spadnie do 115 zł dla wszystkich.',
    );
  });

  it('tells the lowest price after the last tier', () => {
    expect(plain(joinedMessage({ ...coffee, participantCount: 12 }).detail)).toBe(
      'Masz najniższą cenę w tej kampanii: 99 zł.',
    );
  });
});
