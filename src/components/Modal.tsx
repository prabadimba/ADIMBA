import React, { useEffect } from 'react';
import { X } from 'lucide-react';
import { paymentDisplayLabel, TransactionWithItems } from '../types/pos';

interface ModalProps {
  open: boolean;
  onClose: () => void;
  title?: string;
  subtitle?: string;
  maxWidthClass?: string;
  children: React.ReactNode;
  footer?: React.ReactNode;
}

export const Modal: React.FC<ModalProps> = ({
  open,
  onClose,
  title,
  subtitle,
  maxWidthClass = 'max-w-lg',
  children,
  footer,
}) => {
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-slate-950/55 p-0 backdrop-blur-[2px] sm:items-center sm:p-4"
      onClick={onClose}
      role="dialog"
      aria-modal="true"
    >
      <div
        className={`flex max-h-[92vh] w-full flex-col overflow-hidden rounded-t-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)] shadow-2xl sm:rounded-2xl ${maxWidthClass}`}
        onClick={(e) => e.stopPropagation()}
      >
        {(title || subtitle) && (
          <div className="flex items-start justify-between gap-3 border-b border-[var(--pos-outline-variant)] px-5 py-4">
            <div className="min-w-0">
              {title && (
                <h2 className="truncate text-lg font-bold text-[var(--pos-on-surface)]">
                  {title}
                </h2>
              )}
              {subtitle && (
                <p className="mt-0.5 text-xs text-[var(--pos-on-surface-variant)]">
                  {subtitle}
                </p>
              )}
            </div>
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg p-1.5 text-[var(--pos-on-surface-variant)] transition hover:bg-[var(--pos-surface-container)] hover:text-[var(--pos-on-surface)]"
              aria-label="Tutup"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
        )}
        <div className="flex-1 overflow-y-auto px-5 py-4">{children}</div>
        {footer && (
          <div className="border-t border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)]/50 px-5 py-3.5">
            {footer}
          </div>
        )}
      </div>
    </div>
  );
};

interface ConfirmDialogProps {
  open: boolean;
  onClose: () => void;
  onConfirm: () => void;
  title: string;
  message: string;
  confirmLabel?: string;
  cancelLabel?: string;
  destructive?: boolean;
}

export const ConfirmDialog: React.FC<ConfirmDialogProps> = ({
  open,
  onClose,
  onConfirm,
  title,
  message,
  confirmLabel = 'Ya, Lanjutkan',
  cancelLabel = 'Batal',
  destructive = false,
}) => {
  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title}
      maxWidthClass="max-w-md"
      footer={
        <div className="flex justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-4 py-2 text-sm font-semibold text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container)]"
          >
            {cancelLabel}
          </button>
          <button
            type="button"
            onClick={() => {
              onConfirm();
              onClose();
            }}
            className={`rounded-xl px-4 py-2 text-sm font-semibold transition ${
              destructive
                ? 'bg-[var(--pos-error)] text-[var(--pos-on-error)] hover:opacity-90'
                : 'bg-[var(--pos-primary)] text-[var(--pos-on-primary)] hover:opacity-90'
            }`}
          >
            {confirmLabel}
          </button>
        </div>
      }
    >
      <p className="text-sm leading-relaxed text-[var(--pos-on-surface-variant)]">
        {message}
      </p>
    </Modal>
  );
};

export function formatConciseTransactionSummary(txWithItems: TransactionWithItems): string {
  const first = txWithItems.items[0];
  if (!first) {
    const totalQty = txWithItems.items.reduce((s, i) => s + i.quantity, 0);
    return `${totalQty} item`;
  }
  const extra = Math.max(0, txWithItems.items.length - 1);
  const base = `${first.productName} (${first.quantity} ${first.unitName})`;
  return extra > 0 ? `${base} +${extra}` : base;
}

export const TransactionStatusBadge: React.FC<{
  status: string;
  paymentMethod: string;
}> = ({ status, paymentMethod }) => {
  const isVoided = status === 'VOIDED';
  const isUnpaid = status === 'UNPAID';

  const classes = isVoided
    ? 'bg-[var(--pos-error-container)] text-[var(--pos-error)]'
    : isUnpaid
      ? 'bg-[var(--pos-warning-container)] text-[var(--pos-warning)]'
      : 'bg-[var(--pos-success-container)] text-[var(--pos-success)]';

  const label = isVoided
    ? 'Batal'
    : isUnpaid
      ? 'Belum Bayar'
      : paymentDisplayLabel(paymentMethod);

  return (
    <span
      className={`inline-flex items-center rounded-md px-2 py-0.5 text-[11px] font-bold ${classes}`}
    >
      {label}
    </span>
  );
};
