import { useEffect, useRef, type ReactNode } from 'react';
import { useStore } from '../lib/store';

export function Dialog({ title, confirm, danger, onConfirm, onClose, children }: {
  title: string;
  confirm: string;
  danger?: boolean;
  onConfirm: () => void;
  onClose: () => void;
  children: ReactNode;
}) {
  const { t } = useStore();
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => ref.current?.showModal(), []);
  return (
    <dialog ref={ref} onClose={onClose}>
      <form
        method="dialog"
        onSubmit={(e) => {
          if ((e.nativeEvent as SubmitEvent).submitter?.dataset.confirm) onConfirm();
        }}
      >
        <h2>{title}</h2>
        {children}
        <footer>
          <button className="button">{t('cancel')}</button>
          <button className={`button ${danger ? 'danger' : 'primary'}`} data-confirm="1">{confirm}</button>
        </footer>
      </form>
    </dialog>
  );
}
