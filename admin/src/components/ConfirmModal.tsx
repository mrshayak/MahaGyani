import { AlertTriangle } from 'lucide-react';
import { useState } from 'react';

interface ConfirmModalProps {
  open: boolean;
  title: string;
  body: string;
  confirmLabel: string;
  cancelLabel: string;
  tapTwiceHint?: string;
  destructive?: boolean;
  onConfirm: () => Promise<void> | void;
  onClose: () => void;
}

export function ConfirmModal({
  open,
  title,
  body,
  confirmLabel,
  cancelLabel,
  tapTwiceHint,
  destructive = true,
  onConfirm,
  onClose,
}: ConfirmModalProps) {
  const [armed, setArmed] = useState(false);
  const [busy, setBusy] = useState(false);

  if (!open) return null;

  const handleClose = () => {
    setArmed(false);
    setBusy(false);
    onClose();
  };

  const handleClick = async () => {
    if (destructive && !armed) {
      setArmed(true);
      return;
    }
    setBusy(true);
    try {
      await onConfirm();
    } finally {
      setArmed(false);
      setBusy(false);
      onClose();
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/40 p-4 backdrop-blur-xs sm:items-center">
      <div className="bento-card bento-shadow w-full max-w-md p-6">
        <div className="flex items-start gap-3">
          <div
            className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${
              destructive ? 'bg-red-50 text-[#EF4444]' : 'bg-[#EEF3FF] text-[#2563EB]'
            }`}
          >
            <AlertTriangle className="h-5 w-5" />
          </div>
          <div className="min-w-0 flex-1">
            <h3 className="text-base font-bold text-[#0F172A]">{title}</h3>
            <p className="mt-1 text-sm text-[#64748B]">{body}</p>
            {destructive && armed && tapTwiceHint && (
              <p className="mt-2 rounded-lg bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-700">
                {tapTwiceHint}
              </p>
            )}
          </div>
        </div>
        <div className="mt-5 flex gap-3">
          <button
            type="button"
            onClick={handleClose}
            disabled={busy}
            className="flex-1 rounded-xl border border-[#E2E8F0] bg-white px-4 py-2.5 text-sm font-semibold text-[#475569] transition hover:bg-slate-50"
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            onClick={handleClick}
            disabled={busy}
            className={`flex-1 rounded-xl px-4 py-2.5 text-sm font-semibold text-white transition ${
              destructive
                ? armed
                  ? 'bg-[#DC2626] hover:bg-red-700'
                  : 'bg-[#EF4444] hover:bg-red-600'
                : 'royal-gradient hover:opacity-95'
            } disabled:opacity-60`}
          >
            {busy ? '...' : armed ? `${confirmLabel} ✓` : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  );
}
