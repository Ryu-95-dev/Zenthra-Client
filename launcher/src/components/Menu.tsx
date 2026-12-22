import { ChevronUp } from 'lucide-react';
import { useEffect, useRef, useState, type KeyboardEvent, type ReactNode } from 'react';

/** One cell of the launch bar that opens a list above it. */
export function Menu({ label, value, disabled, children }: { label: string; value: ReactNode; disabled?: boolean; children: ReactNode }) {
  const [open, setOpen] = useState(false);
  const root = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const menu = root.current?.querySelector('.menu');
    (menu?.querySelector<HTMLElement>('[aria-checked=true]') ?? menu?.querySelector('button'))?.focus();
    const outside = (e: PointerEvent) => !root.current?.contains(e.target as Node) && setOpen(false);
    window.addEventListener('pointerdown', outside);
    return () => window.removeEventListener('pointerdown', outside);
  }, [open]);

  const close = () => {
    setOpen(false);
    root.current?.querySelector<HTMLElement>('.dock-value')?.focus();
  };
  const onKeyDown = (e: KeyboardEvent) => {
    if (!open) return;
    if (e.key === 'Escape') close();
    const step = { ArrowDown: 1, ArrowUp: -1 }[e.key];
    if (!step) return;
    e.preventDefault();
    const items = [...root.current!.querySelectorAll<HTMLElement>('.menu button')];
    items[items.indexOf(document.activeElement as HTMLElement) + step]?.focus();
  };

  return (
    <div className="dock-cell" ref={root} onKeyDown={onKeyDown}>
      <span className="dock-label">{label}</span>
      <button className="dock-value" aria-haspopup="menu" aria-expanded={open} disabled={disabled} onClick={() => setOpen(!open)}>
        {value}
        <ChevronUp size={14} />
      </button>
      {open && (
        <div className="menu" role="menu" aria-label={label} onClick={(e) => (e.target as HTMLElement).closest('button') && close()}>
          {children}
        </div>
      )}
    </div>
  );
}
