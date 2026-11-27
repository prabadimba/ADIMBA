import React, { useMemo, useState } from 'react';
import { Edit3, Plus, Receipt, Trash2 } from 'lucide-react';
import { usePos } from '../store/PosContext';
import { Expense, EXPENSE_CATEGORIES, USER_ROLE_META } from '../types/pos';
import {
  formatDateOnly,
  formatRupiah,
  toDateInputValue,
} from '../utils/currency';
import { ConfirmDialog, Modal } from '../components/Modal';

export const PengeluaranScreen: React.FC = () => {
  const { expenses, saveExpense, deleteExpense } = usePos();

  const [editorOpen, setEditorOpen] = useState(false);
  const [editing, setEditing] = useState<Expense | null>(null);
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState(EXPENSE_CATEGORIES[0]);
  const [amountText, setAmountText] = useState('');
  const [dateStr, setDateStr] = useState(() => toDateInputValue(Date.now()));
  const [notes, setNotes] = useState('');
  const [deleteTarget, setDeleteTarget] = useState<Expense | null>(null);

  const totalExpenses = useMemo(
    () => expenses.reduce((sum, e) => sum + e.amount, 0),
    [expenses]
  );

  const openEditor = (exp: Expense | null) => {
    setEditing(exp);
    setTitle(exp?.title ?? '');
    setCategory(exp?.category ?? EXPENSE_CATEGORIES[0]);
    setAmountText(exp ? String(exp.amount) : '');
    setDateStr(toDateInputValue(exp?.createdAt ?? Date.now()));
    setNotes(exp?.notes ?? '');
    setEditorOpen(true);
  };

  const handleSave = () => {
    if (!title.trim()) return;
    const amt = parseInt(amountText.replace(/\D/g, ''), 10) || 0;
    const ts = dateStr
      ? new Date(`${dateStr}T12:00:00`).getTime()
      : Date.now();
    saveExpense({
      existingId: editing?.id ?? null,
      title,
      category,
      amount: amt,
      notes,
      createdAt: Number.isFinite(ts) ? ts : Date.now(),
    });
    setEditorOpen(false);
  };

  return (
    <div className="mx-auto max-w-4xl space-y-4 p-4 pb-24 lg:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-extrabold text-[var(--pos-on-surface)]">
            Biaya &amp; Pengeluaran Toko
          </h2>
          <p className="text-xs text-[var(--pos-on-surface-variant)]">
            Catat biaya operasional, listrik, gaji, transportasi, dan kebutuhan toko
          </p>
        </div>

        <button
          type="button"
          onClick={() => openEditor(null)}
          className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] shadow-sm hover:opacity-95"
        >
          <Plus className="h-4 w-4" />
          Catat Pengeluaran
        </button>
      </div>

      {/* Total Card */}
      <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4">
        <div className="text-xs font-semibold text-[var(--pos-on-surface-variant)]">
          Total Akumulasi Pengeluaran ({expenses.length} catatan)
        </div>
        <div className="mt-1 font-mono-num text-2xl font-black text-[var(--pos-error)]">
          {formatRupiah(totalExpenses)}
        </div>
      </div>

      {/* Expense List */}
      {expenses.length === 0 ? (
        <div className="flex flex-col items-center justify-center rounded-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-10 text-center">
          <Receipt className="mb-3 h-10 w-10 text-[var(--pos-primary)]" />
          <h3 className="text-base font-extrabold">Belum Ada Pengeluaran</h3>
          <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
            Tekan &quot;Catat Pengeluaran&quot; untuk menghitung laba bersih yang akurat di Laporan.
          </p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {expenses.map((exp) => (
            <div
              key={exp.id}
              className="flex flex-col justify-between gap-3 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4 sm:flex-row sm:items-center"
            >
              <div className="min-w-0 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="rounded-md bg-[var(--pos-primary-container)] px-2 py-0.5 text-[11px] font-bold text-[var(--pos-on-primary-container)]">
                    {exp.category}
                  </span>
                  <span className="text-xs text-[var(--pos-on-surface-variant)]">
                    {formatDateOnly(exp.createdAt)} •{' '}
                    {USER_ROLE_META[exp.actorRole]?.label ?? exp.actorRole}
                  </span>
                </div>
                <h4 className="text-sm font-bold text-[var(--pos-on-surface)]">
                  {exp.title}
                </h4>
                {exp.notes && (
                  <p className="text-xs text-[var(--pos-on-surface-variant)]">
                    {exp.notes}
                  </p>
                )}
              </div>

              <div className="flex items-center justify-between gap-2 sm:justify-end">
                <span className="font-mono-num text-base font-black text-[var(--pos-error)]">
                  {formatRupiah(exp.amount)}
                </span>
                <div className="flex items-center gap-1">
                  <button
                    type="button"
                    onClick={() => openEditor(exp)}
                    className="rounded-xl p-2 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-surface-container)] hover:text-[var(--pos-primary)]"
                    title="Edit pengeluaran"
                  >
                    <Edit3 className="h-4 w-4" />
                  </button>
                  <button
                    type="button"
                    onClick={() => setDeleteTarget(exp)}
                    className="rounded-xl p-2 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                    title="Hapus pengeluaran"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <Modal
        open={editorOpen}
        onClose={() => setEditorOpen(false)}
        title={editing ? 'Edit Pengeluaran' : 'Catat Pengeluaran Baru'}
        maxWidthClass="max-w-md"
        footer={
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setEditorOpen(false)}
              className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-4 py-2 text-xs font-semibold"
            >
              Batal
            </button>
            <button
              type="button"
              onClick={handleSave}
              disabled={!title.trim()}
              className="rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] disabled:opacity-40"
            >
              Simpan
            </button>
          </div>
        }
      >
        <div className="space-y-3">
          <div>
            <label className="mb-1 block text-xs font-semibold">
              Keperluan / Nama Pengeluaran *
            </label>
            <input
              type="text"
              placeholder="Contoh: Token Listrik, Plastik Packing"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs font-semibold">
                Kategori
              </label>
              <select
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
              >
                {EXPENSE_CATEGORIES.map((cat) => (
                  <option key={cat} value={cat}>
                    {cat}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold">Tanggal</label>
              <input
                type="date"
                value={dateStr}
                onChange={(e) => setDateStr(e.target.value)}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
              />
            </div>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold">
              Nominal (Rp) *
            </label>
            <input
              type="text"
              inputMode="numeric"
              placeholder="0"
              value={amountText}
              onChange={(e) => setAmountText(e.target.value.replace(/\D/g, ''))}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm font-bold"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold">
              Catatan (opsional)
            </label>
            <input
              type="text"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
        </div>
      </Modal>

      <ConfirmDialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) deleteExpense(deleteTarget.id);
        }}
        title="Hapus Pengeluaran?"
        message={`Catatan "${deleteTarget?.title ?? ''}" akan dihapus.`}
        confirmLabel="Hapus"
        destructive
      />
    </div>
  );
};
