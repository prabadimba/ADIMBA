import React, { useMemo, useState } from 'react';
import {
  Ban,
  Edit3,
  Plus,
  ReceiptText,
  Search,
  ShoppingCart,
  Trash2,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import { TransactionWithItems } from '../types/pos';
import { formatDateTime, formatRupiah } from '../utils/currency';
import {
  ConfirmDialog,
  formatConciseTransactionSummary,
  TransactionStatusBadge,
} from '../components/Modal';
import { EditTransactionSheet } from '../components/EditTransactionSheet';

type StatusFilter = 'ALL' | 'COMPLETED' | 'UNPAID' | 'VOIDED';

export const RiwayatScreen: React.FC = () => {
  const {
    activeRole,
    transactionsWithItems,
    setLatestReceipt,
    setEditingTransaction,
    copyTransactionToCart,
    voidTransaction,
    deleteTransaction,
  } = usePos();

  const isAdmin = activeRole === 'ADMIN';
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [addPastOpen, setAddPastOpen] = useState(false);
  const [voidTarget, setVoidTarget] = useState<TransactionWithItems | null>(
    null
  );
  const [deleteTarget, setDeleteTarget] = useState<TransactionWithItems | null>(
    null
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return transactionsWithItems.filter((tw) => {
      const tx = tw.transaction;
      if (statusFilter !== 'ALL' && tx.status !== statusFilter) return false;
      return (
        !q ||
        tx.receiptNumber.toLowerCase().includes(q) ||
        tx.customerName.toLowerCase().includes(q) ||
        tw.items.some((i) => i.productName.toLowerCase().includes(q))
      );
    });
  }, [transactionsWithItems, search, statusFilter]);

  return (
    <div className="mx-auto max-w-5xl space-y-4 p-4 pb-24 lg:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-extrabold text-[var(--pos-on-surface)]">
            Riwayat Transaksi
          </h2>
          <p className="text-xs text-[var(--pos-on-surface-variant)]">
            Ketuk nota untuk cetak ulang A6/A5, salin ke keranjang, edit, atau batalkan
          </p>
        </div>

        {isAdmin && (
          <button
            type="button"
            onClick={() => setAddPastOpen(true)}
            className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] shadow-sm hover:opacity-95"
          >
            <Plus className="h-4 w-4" />
            Tambah Transaksi Lampau
          </button>
        )}
      </div>

      {/* Search & Status Pills */}
      <div className="space-y-2.5">
        <div className="relative">
          <Search className="absolute top-3 left-3.5 h-4 w-4 text-[var(--pos-on-surface-variant)]" />
          <input
            type="text"
            placeholder="Cari no. faktur, nama pelanggan, atau barang…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="w-full rounded-2xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] py-2.5 pr-4 pl-10 text-sm focus:border-[var(--pos-primary)] focus:outline-none"
          />
        </div>

        <div className="flex flex-wrap gap-1.5">
          {(
            [
              { key: 'ALL', label: 'Semua' },
              { key: 'COMPLETED', label: 'Lunas' },
              { key: 'UNPAID', label: 'Kasbon (Belum Bayar)' },
              { key: 'VOIDED', label: 'Dibatalkan' },
            ] as { key: StatusFilter; label: string }[]
          ).map((tab) => (
            <button
              key={tab.key}
              type="button"
              onClick={() => setStatusFilter(tab.key)}
              className={`rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                statusFilter === tab.key
                  ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                  : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)]'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>
      </div>

      {/* List */}
      {filtered.length === 0 ? (
        <div className="flex flex-col items-center justify-center rounded-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-10 text-center">
          <ReceiptText className="mb-3 h-10 w-10 text-[var(--pos-primary)]" />
          <h3 className="text-base font-extrabold">Belum Ada Transaksi</h3>
          <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
            Transaksi yang diselesaikan di Kasir akan muncul di sini.
          </p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {filtered.map((tw) => {
            const tx = tw.transaction;
            const isKasbon =
              tx.paymentMethod === 'KASBON' || tx.status === 'UNPAID';
            const canEdit = isAdmin || (activeRole === 'KASIR' && isKasbon);
            const canDelete = isAdmin;

            return (
              <div
                key={tx.id}
                onClick={() => setLatestReceipt(tw)}
                className="cursor-pointer rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4 transition hover:border-[var(--pos-primary)]/40 hover:shadow-sm"
              >
                <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                  <div className="min-w-0 space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-mono-num text-sm font-black text-[var(--pos-primary)]">
                        {tx.receiptNumber}
                      </span>
                      <TransactionStatusBadge
                        status={tx.status}
                        paymentMethod={tx.paymentMethod}
                      />
                      <span className="text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                        • {tx.customerName}
                      </span>
                    </div>
                    <p className="truncate text-xs font-semibold text-[var(--pos-on-surface)]">
                      {formatConciseTransactionSummary(tw)}
                    </p>
                    <p className="text-[11px] text-[var(--pos-on-surface-variant)]">
                      {formatDateTime(tx.createdAt)} • Kasir:{' '}
                      {tx.cashierName || '-'}
                    </p>
                  </div>

                  <div
                    className="flex flex-wrap items-center justify-between gap-2 sm:justify-end"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <span
                      className={`font-mono-num text-base font-black ${
                        tx.status === 'VOIDED'
                          ? 'line-through opacity-50'
                          : 'text-[var(--pos-on-surface)]'
                      }`}
                    >
                      {formatRupiah(tx.totalAmount)}
                    </span>

                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => copyTransactionToCart(tw)}
                        className="rounded-xl p-2 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-surface-container)] hover:text-[var(--pos-primary)]"
                        title="Salin daftar produk ke keranjang"
                      >
                        <ShoppingCart className="h-4 w-4" />
                      </button>

                      {canEdit && (
                        <button
                          type="button"
                          onClick={() => setEditingTransaction(tw)}
                          className="rounded-xl p-2 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-surface-container)] hover:text-[var(--pos-primary)]"
                          title="Edit transaksi"
                        >
                          <Edit3 className="h-4 w-4" />
                        </button>
                      )}

                      {tx.status !== 'VOIDED' && (
                        <button
                          type="button"
                          onClick={() => setVoidTarget(tw)}
                          className="rounded-xl p-2 text-[var(--pos-warning)] hover:bg-[var(--pos-warning-container)]"
                          title="Batalkan (Void) transaksi"
                        >
                          <Ban className="h-4 w-4" />
                        </button>
                      )}

                      {canDelete && (
                        <button
                          type="button"
                          onClick={() => setDeleteTarget(tw)}
                          className="rounded-xl p-2 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                          title="Hapus permanen"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      )}
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      <EditTransactionSheet
        open={addPastOpen}
        existingTransaction={null}
        onClose={() => setAddPastOpen(false)}
      />

      <ConfirmDialog
        open={voidTarget !== null}
        onClose={() => setVoidTarget(null)}
        onConfirm={() => {
          if (voidTarget) voidTransaction(voidTarget.transaction.id);
        }}
        title="Batalkan (Void) Transaksi?"
        message={`Nota ${voidTarget?.transaction.receiptNumber ?? ''} akan dibatalkan dan stok barang akan dikembalikan otomatis.`}
        confirmLabel="Ya, Batalkan"
        destructive
      />

      <ConfirmDialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) deleteTransaction(deleteTarget.transaction.id);
        }}
        title="Hapus Riwayat Transaksi?"
        message={`Nota ${deleteTarget?.transaction.receiptNumber ?? ''} akan dihapus permanen. Stok & saldo Kasbon disesuaikan otomatis.`}
        confirmLabel="Hapus Permanen"
        destructive
      />
    </div>
  );
};
