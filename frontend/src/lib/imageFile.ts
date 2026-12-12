/**
 * Checks of a photo before it is sent (D39): the same rules as the server, so the user learns at
 * once that a file will be refused. The server checks again; the type is recognized by the first
 * bytes of the file, not by its name or the type the browser reports.
 */

export const MAX_IMAGE_BYTES = 5 * 1024 * 1024;

/** For `<input accept>`: the file dialog shows these; on a phone it offers the camera and the gallery. */
export const IMAGE_ACCEPT = 'image/jpeg,image/png,image/webp';

/** Bytes read from the start of a file for {@link sniffImageType}. */
export const IMAGE_HEAD_BYTES = 12;

export type ImageKind = 'jpeg' | 'png' | 'webp';

const startsWith = (bytes: Uint8Array, offset: number, prefix: readonly number[]) =>
  bytes.length >= offset + prefix.length && prefix.every((b, i) => bytes[offset + i] === b);

const ascii = (text: string) => [...text].map((c) => c.charCodeAt(0));

/** JPEG, PNG or WebP by the magic bytes; `null` for anything else (text, GIF, HEIC, a cut file). */
export function sniffImageType(head: Uint8Array): ImageKind | null {
  if (startsWith(head, 0, [0xff, 0xd8, 0xff])) return 'jpeg';
  if (startsWith(head, 0, [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a])) return 'png';
  if (startsWith(head, 0, ascii('RIFF')) && startsWith(head, 8, ascii('WEBP'))) return 'webp';
  return null;
}

export interface FileInfo {
  name: string;
  /** As reported by the browser; may be empty. Only used to explain HEIC. */
  type: string;
  size: number;
}

const isHeic = (file: FileInfo) => /^image\/hei[cf]/i.test(file.type) || /\.hei[cf]$/i.test(file.name);

/** 5 452 595 → "5,2 MB". */
export function formatMegabytes(bytes: number): string {
  return `${(bytes / (1024 * 1024)).toFixed(1).replace('.', ',')} MB`;
}

/**
 * What is wrong with the file, in Polish, or `null` when it may be sent.
 *
 * @param head the first {@link IMAGE_HEAD_BYTES} bytes of the file
 */
export function imageFileProblem(file: FileInfo, head: Uint8Array): string | null {
  if (file.size === 0) {
    return 'Plik jest pusty. Wybierz inne zdjęcie.';
  }
  if (sniffImageType(head) === null) {
    return isHeic(file)
      ? 'Zdjęcia HEIC nie są obsługiwane. Zapisz je jako JPEG i spróbuj ponownie.'
      : 'To nie jest zdjęcie JPEG, PNG ani WebP. Wybierz inny plik.';
  }
  if (file.size > MAX_IMAGE_BYTES) {
    return `Zdjęcie ma ${formatMegabytes(file.size)}, a może mieć najwyżej 5 MB. Wybierz mniejszy plik.`;
  }
  return null;
}

/** The first bytes of a file, for {@link imageFileProblem}. */
export async function readHead(file: Blob): Promise<Uint8Array> {
  return new Uint8Array(await file.slice(0, IMAGE_HEAD_BYTES).arrayBuffer());
}
