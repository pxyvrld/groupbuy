import { useCallback, useEffect, useRef, useState } from 'react';

import { uploadImage } from '../../api/images';
import type { CampaignImage } from '../../api/types';
import { messageFor } from '../../i18n/errors';
import { imageFileProblem, readHead } from '../../lib/imageFile';

export type UploadState =
  | { status: 'idle' }
  | { status: 'uploading'; progress: number }
  /** The server or the network refused the photo; it may be sent again. */
  | { status: 'failed'; message: string };

export interface ImageUpload {
  state: UploadState;
  /** Why the last chosen file was not taken (type, size); the photo chosen before stays. */
  rejection: string | null;
  /** The chosen file shown at once, before and while it is sent; `null` without a new file. */
  preview: string | null;
  uploading: boolean;
  /** Checks the file, shows it and sends it; replaces a photo chosen before. */
  choose: (file: File) => void;
  /** Sends the last chosen file again after an error of the server or the network. */
  retry: () => void;
  /** Forgets the photo (and stops sending it). */
  remove: () => void;
  /** Drops what was chosen here without touching the form, e.g. when the form is loaded again. */
  reset: () => void;
}

/**
 * Upload of the campaign photo (D39). It lives in the wizard, not in the product step, so moving
 * to another step does not stop the upload. `onChange` gets the stored photo, or `null` when the
 * photo is removed or replaced by one not sent yet.
 */
export function useImageUpload(onChange: (image: CampaignImage | null) => void): ImageUpload {
  const [state, setState] = useState<UploadState>({ status: 'idle' });
  const [rejection, setRejection] = useState<string | null>(null);
  const [preview, setPreview] = useState<string | null>(null);
  const file = useRef<File | null>(null);
  const controller = useRef<AbortController | null>(null);
  const onChangeRef = useRef(onChange);
  useEffect(() => {
    onChangeRef.current = onChange;
  });

  // The object URL of the preview is released when it changes and when the wizard closes.
  useEffect(() => {
    if (!preview) return undefined;
    return () => URL.revokeObjectURL(preview);
  }, [preview]);
  useEffect(() => () => controller.current?.abort(), []);

  const send = useCallback((chosen: File) => {
    controller.current?.abort();
    const current = new AbortController();
    controller.current = current;
    setState({ status: 'uploading', progress: 0 });
    uploadImage(chosen, {
      signal: current.signal,
      onProgress: (progress) => {
        if (controller.current === current) setState({ status: 'uploading', progress });
      },
    }).then(
      (image) => {
        if (controller.current !== current) return;
        controller.current = null;
        setState({ status: 'idle' });
        onChangeRef.current(image);
      },
      (error: unknown) => {
        if (controller.current !== current || (error instanceof DOMException && error.name === 'AbortError')) return;
        controller.current = null;
        setState({ status: 'failed', message: messageFor(error) });
      },
    );
  }, []);

  const choose = useCallback(
    (chosen: File) => {
      void readHead(chosen).then((head) => {
        const problem = imageFileProblem(chosen, head);
        if (problem) {
          // The photo chosen before stays, also one still being sent.
          setRejection(problem);
          return;
        }
        setRejection(null);
        file.current = chosen;
        setPreview(URL.createObjectURL(chosen));
        onChangeRef.current(null);
        send(chosen);
      });
    },
    [send],
  );

  const retry = useCallback(() => {
    if (file.current) send(file.current);
  }, [send]);

  const reset = useCallback(() => {
    controller.current?.abort();
    controller.current = null;
    file.current = null;
    setPreview(null);
    setRejection(null);
    setState({ status: 'idle' });
  }, []);

  const remove = useCallback(() => {
    reset();
    onChangeRef.current(null);
  }, [reset]);

  return { state, rejection, preview, uploading: state.status === 'uploading', choose, retry, remove, reset };
}
