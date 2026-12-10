import { fieldErrors } from '../i18n/errors';

/**
 * Field errors of a 400 response as form paths: the API names fields like `priceTiers[1].unitPrice`
 * (docs/api.md), react-hook-form like `priceTiers.1.unitPrice`. Errors of the whole object come
 * under `''`.
 */
export function serverFieldErrors(error: unknown): Record<string, string> {
  return Object.fromEntries(
    Object.entries(fieldErrors(error)).map(([field, message]) => [field.replace(/\[(\d+)\]/g, '.$1'), message]),
  );
}
