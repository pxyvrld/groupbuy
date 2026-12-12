import { describe, expect, it } from 'vitest';

import { formatMegabytes, imageFileProblem, MAX_IMAGE_BYTES, readHead, sniffImageType } from './imageFile';

const JPEG = [0xff, 0xd8, 0xff, 0xe0, 0, 0x10, 0x4a, 0x46, 0x49, 0x46, 0, 1];
const PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0x0d];
const WEBP = [...'RIFF'].map((c) => c.charCodeAt(0)).concat([0x24, 0, 0, 0], [...'WEBP'].map((c) => c.charCodeAt(0)));
const bytes = (values: number[]) => new Uint8Array(values);
const text = (value: string) => new TextEncoder().encode(value);

const file = (name: string, type: string, size: number) => ({ name, type, size });

describe('sniffImageType', () => {
  it('recognizes JPEG, PNG and WebP by their first bytes', () => {
    expect(sniffImageType(bytes(JPEG))).toBe('jpeg');
    expect(sniffImageType(bytes(PNG))).toBe('png');
    expect(sniffImageType(bytes(WEBP))).toBe('webp');
  });

  it('refuses other formats and cut files', () => {
    expect(sniffImageType(text('GIF89a......'))).toBeNull();
    expect(sniffImageType(text('RIFF\0\0\0\0WAVE'))).toBeNull();
    expect(sniffImageType(text('\0\0\0\u0018ftypheic'))).toBeNull();
    expect(sniffImageType(bytes([0xff, 0xd8]))).toBeNull();
    expect(sniffImageType(new Uint8Array())).toBeNull();
  });
});

describe('imageFileProblem', () => {
  it('accepts photos up to 5 MB', () => {
    expect(imageFileProblem(file('miod.jpg', 'image/jpeg', 1_200_000), bytes(JPEG))).toBeNull();
    expect(imageFileProblem(file('miod.png', 'image/png', MAX_IMAGE_BYTES), bytes(PNG))).toBeNull();
    expect(imageFileProblem(file('miod.webp', 'image/webp', 300_000), bytes(WEBP))).toBeNull();
  });

  it('refuses a file over 5 MB', () => {
    const problem = imageFileProblem(file('duze.jpg', 'image/jpeg', MAX_IMAGE_BYTES + 1), bytes(JPEG));
    expect(problem).toContain('5,0 MB');
    expect(problem).toContain('najwyżej 5 MB');
  });

  it('refuses text named like a photo, whatever the browser reports', () => {
    expect(imageFileProblem(file('zdjecie.jpg', 'image/jpeg', 33), text('To nie jest zdjęcie.'))).toBe(
      'To nie jest zdjęcie JPEG, PNG ani WebP. Wybierz inny plik.',
    );
  });

  it('trusts the content when the browser reports no type', () => {
    expect(imageFileProblem(file('IMG_2041', '', 800_000), bytes(JPEG))).toBeNull();
  });

  it('explains HEIC photos', () => {
    const heic = text('\0\0\0\u0018ftypheic');
    expect(imageFileProblem(file('IMG_2041.HEIC', '', 2_000_000), heic)).toContain('HEIC');
    expect(imageFileProblem(file('photo', 'image/heic', 2_000_000), heic)).toContain('HEIC');
  });

  it('refuses an empty file', () => {
    expect(imageFileProblem(file('pusty.jpg', 'image/jpeg', 0), new Uint8Array())).toContain('pusty');
  });

  it('checks the type before the size', () => {
    expect(imageFileProblem(file('film.mp4', 'video/mp4', 40_000_000), text('\0\0\0\u0018ftypisom'))).toContain(
      'nie jest zdjęcie JPEG',
    );
  });
});

describe('readHead', () => {
  it('reads the first 12 bytes of a file', async () => {
    const head = await readHead(new Blob([bytes([...JPEG, 1, 2, 3, 4])]));
    expect([...head]).toEqual(JPEG);
  });
});

describe('formatMegabytes', () => {
  it('uses a Polish decimal comma', () => {
    expect(formatMegabytes(5_452_595)).toBe('5,2 MB');
  });
});
