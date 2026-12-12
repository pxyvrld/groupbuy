import { ImagePlus, RefreshCw, Trash2 } from 'lucide-react';
import { useId, useState, type ChangeEvent, type DragEvent } from 'react';

import type { CampaignImage } from '../../api/types';
import { IMAGE_ACCEPT } from '../../lib/imageFile';
import { buttonClass } from '../../ui/button';
import { FieldError } from '../../ui/Field';
import type { ImageUpload } from './useImageUpload';
import styles from './ImagePicker.module.css';

interface Props {
  /** The stored photo of the form (an edited campaign, or a finished upload). */
  image: CampaignImage | null;
  upload: ImageUpload;
  /** An error of the server about the photo, from saving the campaign. */
  error?: string;
}

/**
 * Photo of the campaign (D39): a file dialog or drag and drop, the photo shown at once, the
 * progress of sending, change and removal. On a phone the file dialog offers the camera and the
 * gallery: the input has no `capture`, which would allow only the camera.
 */
export function ImagePicker({ image, upload, error }: Props) {
  const id = useId();
  const hintId = `${id}-hint`;
  const errorId = `${id}-error`;
  const [dragging, setDragging] = useState(false);
  const { state, preview, rejection } = upload;
  const shown = preview ?? image?.url ?? null;
  const message = rejection ?? (state.status === 'failed' ? state.message : null) ?? error;
  const percent = state.status === 'uploading' ? Math.round(state.progress * 100) : 0;

  const onFiles = (files: FileList | null) => {
    const file = files?.[0];
    if (file) upload.choose(file);
  };
  const onInput = (event: ChangeEvent<HTMLInputElement>) => {
    onFiles(event.target.files);
    // The same file chosen again after removing it must still fire a change.
    event.target.value = '';
  };
  const onDragOver = (event: DragEvent) => {
    if (!event.dataTransfer.types.includes('Files')) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = 'copy';
    setDragging(true);
  };
  const onDrop = (event: DragEvent) => {
    event.preventDefault();
    setDragging(false);
    onFiles(event.dataTransfer.files);
  };

  const input = (
    <input
      id={id}
      type="file"
      accept={IMAGE_ACCEPT}
      className="visually-hidden"
      aria-describedby={[hintId, message && errorId].filter(Boolean).join(' ')}
      aria-invalid={message ? true : undefined}
      onChange={onInput}
    />
  );

  return (
    <div
      className={styles.picker}
      data-dragging={dragging || undefined}
      onDragOver={onDragOver}
      onDragLeave={() => setDragging(false)}
      onDrop={onDrop}
    >
      <p className={styles.label}>Zdjęcie (opcjonalnie)</p>

      {shown ? (
        <div className={styles.chosen}>
          <div className={styles.frame}>
            <img src={shown} alt="Podgląd zdjęcia produktu" className={styles.image} />
            {state.status === 'uploading' && (
              <div className={styles.progress}>
                <div
                  className={styles.bar}
                  role="progressbar"
                  aria-label="Wysyłanie zdjęcia"
                  aria-valuemin={0}
                  aria-valuemax={100}
                  aria-valuenow={percent}
                >
                  <div className={styles.barFill} style={{ width: `${percent}%` }} />
                </div>
                <span className="num">Wysyłanie… {percent}%</span>
              </div>
            )}
          </div>
          <div className={styles.actions}>
            <label htmlFor={id} className={buttonClass('secondary', { size: 'small', className: styles.changeButton })}>
              <ImagePlus size={16} aria-hidden="true" />
              Zmień zdjęcie
              {input}
            </label>
            {state.status === 'failed' && (
              <button type="button" className={buttonClass('secondary', { size: 'small' })} onClick={upload.retry}>
                <RefreshCw size={16} aria-hidden="true" />
                Spróbuj ponownie
              </button>
            )}
            <button type="button" className={buttonClass('link', { size: 'small' })} onClick={upload.remove}>
              <Trash2 size={16} aria-hidden="true" />
              Usuń
            </button>
          </div>
        </div>
      ) : (
        <label htmlFor={id} className={styles.dropzone}>
          <ImagePlus size={28} aria-hidden="true" className={styles.dropIcon} />
          <span className={`${styles.dropText} ${styles.pointerText}`}>
            Przeciągnij zdjęcie tutaj albo <span className={styles.chooseLink}>wybierz plik</span>
          </span>
          <span className={`${styles.dropText} ${styles.touchText}`}>
            <span className={styles.chooseLink}>Zrób zdjęcie albo wybierz z galerii</span>
          </span>
          {input}
        </label>
      )}

      <p id={hintId} className={styles.hint}>
        JPEG, PNG lub WebP, do 5 MB. Usuwamy z pliku dane o miejscu zrobienia zdjęcia i aparacie.
      </p>
      <FieldError id={errorId}>{message ?? undefined}</FieldError>
    </div>
  );
}
