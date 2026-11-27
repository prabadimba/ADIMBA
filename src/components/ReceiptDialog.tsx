import React, { useState } from 'react';
import {
  Copy,
  Edit3,
  Printer,
  Share2,
  ShoppingCart,
  StickyNote,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import { InvoicePaperSize } from '../types/pos';
import { buildPlainTextReceipt } from '../utils/currency';
import { Modal } from './Modal';
import { ReceiptPreviewCard } from './ReceiptPreviewCard';

export const ReceiptDialog: React.FC = () => {
  const {
    latestReceipt,
    setLatestReceipt,
    storeProfile,
    activeRole,
    setEditingTransaction,
    copyTransactionToCart,
    showSnackbar,
  } = usePos();

  const [paperSize, setPaperSize] = useState<InvoicePaperSize>('A6');

  if (!latestReceipt) return null;

  const tx = latestReceipt.transaction;
  const isKasbon = tx.paymentMethod === 'KASBON' || tx.status === 'UNPAID';
  const canEdit =
    activeRole === 'ADMIN' || (activeRole === 'KASIR' && isKasbon);
  const canCopyToCart = activeRole !== 'SO';

  const handlePrint = (size: InvoicePaperSize) => {
    setPaperSize(size);
    const cls = size === 'A6' ? 'print-a6' : 'print-a5';
    document.body.classList.remove('print-a6', 'print-a5');
    document.body.classList.add(cls);
    window.setTimeout(() => {
      window.print();
      document.body.classList.remove('print-a6', 'print-a5');
    }, 60);
  };

  const handleShareOrCopy = async () => {
    const text = buildPlainTextReceipt(latestReceipt, storeProfile);
    if (navigator.share) {
      try {
        await navigator.share({
          title: `Struk ${tx.receiptNumber}`,
          text,
        });
        return;
      } catch {
        // Fallback to clipboard if user cancels or share fails
      }
    }
    try {
      await navigator.clipboard.writeText(text);
      showSnackbar('Teks struk disalin ke clipboard');
    } catch {
      showSnackbar('Gagal menyalin teks struk');
    }
  };

  return (
    <Modal
      open={Boolean(latestReceipt)}
      onClose={() => setLatestReceipt(null)}
      title={`Struk ${tx.receiptNumber}`}
      subtitle="Siap cetak A6 / A5 atau bagikan teks nota"
      maxWidthClass="max-w-lg"
      footer={
        <div className="space-y-2">
          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => handlePrint('A6')}
              className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-xs font-bold text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container)]"
            >
              <Printer className="h-3.5 w-3.5 text-[var(--pos-primary)]" />
              Cetak A6 (105×148)
            </button>
            <button
              type="button"
              onClick={() => handlePrint('A5')}
              className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-xs font-bold text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container)]"
            >
              <Printer className="h-3.5 w-3.5 text-[var(--pos-primary)]" />
              Cetak A5 (148×210)
            </button>
          </div>

          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={handleShareOrCopy}
              className="inline-flex flex-1 items-center justify-center gap-1.5 rounded-xl bg-[var(--pos-primary-container)] px-3 py-2 text-xs font-bold text-[var(--pos-on-primary-container)] transition hover:opacity-90"
            >
              {typeof navigator !== 'undefined' && 'share' in navigator ? (
                <Share2 className="h-3.5 w-3.5" />
              ) : (
                <Copy className="h-3.5 w-3.5" />
              )}
              Salin / Bagikan Teks
            </button>

            {canCopyToCart && (
              <button
                type="button"
                onClick={() => {
                  const ok = copyTransactionToCart(latestReceipt);
                  if (ok) setLatestReceipt(null);
                }}
                className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-xs font-bold text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container)]"
              >
                <ShoppingCart className="h-3.5 w-3.5" />
                Salin ke Keranjang
              </button>
            )}

            {canEdit && (
              <button
                type="button"
                onClick={() => {
                  const target = latestReceipt;
                  setLatestReceipt(null);
                  setEditingTransaction(target);
                }}
                className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-xs font-bold text-[var(--pos-on-surface)] transition hover:bg-[var(--pos-surface-container)]"
              >
                <Edit3 className="h-3.5 w-3.5" />
                Edit Nota
              </button>
            )}
          </div>
        </div>
      }
    >
      <div className="space-y-3" data-paper-size={paperSize}>
        <ReceiptPreviewCard
          transactionWithItems={latestReceipt}
          storeProfile={storeProfile}
          printable
        />

        {tx.notes.trim() && (
          <div className="flex items-start gap-2 rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3 text-xs">
            <StickyNote className="mt-0.5 h-4 w-4 shrink-0 text-[var(--pos-secondary)]" />
            <div>
              <div className="font-bold text-[var(--pos-on-surface)]">
                Catatan Internal Transaksi (Tidak Tercetak di Struk)
              </div>
              <p className="mt-0.5 text-[var(--pos-on-surface-variant)]">
                {tx.notes}
              </p>
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
};
