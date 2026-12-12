import { fieldErrors } from '../i18n/errors';

/** Request fields whose form field has another name: the form keeps the whole photo, the API its id. */
const FORM_FIELDS: Record<string, string> = { imageId: 'image' };

/**
 * Field errors of a 400 response as form paths: the API names fields like `priceTiers[1].unitPrice`
 * (docs/api.md), react-hook-form like `priceTiers.1.unitPrice`. Errors of the whole object come
 * under `''`.
 */
export function serverFieldErrors(error: unknown): Record<string, string> {
  return Object.fromEntries(
    Object.entries(fieldErrors(error)).map(([field, message]) => {
      const path = field.replace(/\[(\d+)\]/g, '.$1');
      return [FORM_FIELDS[path] ?? path, message];
    }),
  );
}
