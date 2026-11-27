import React, { useMemo, useState } from 'react';
import {
  Banknote,
  Edit3,
  History,
  Phone,
  Plus,
  Search,
  Sparkles,
  Trash2,
  Users,
  Wallet,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import { Customer } from '../types/pos';
import { formatDateTime, formatRupiah } from '../utils/currency';
import {
  AlphabetFilterBar,
  matchesAlphabetFilter,
} from '../components/AlphabetFilterBar';
import {
  ConfirmDialog,
  formatConciseTransactionSummary,
  Modal,
  TransactionStatusBadge,
} from '../components/Modal';

export const PelangganScreen: React.FC = () => {
  const {
    activeRole,
    customers,
    transactionsWithItems,
    saveCustomer,
    deleteCustomer,
    payCustomerKasbon,
    seedStarterCustomers,
    setLatestReceipt,
    openKasbonTransactionForEdit,
  } = usePos();

  const isAdmin = activeRole === 'ADMIN';
  const [search, setSearch] = useState('');
  const [onlyKasbon, setOnlyKasbon] = useState(false);
  const [alphabetFilter, setAlphabetFilter] = useState('ALL');

  // Editor modal
  const [editorOpen, setEditorOpen] = useState(false);
  const [editingCustomer, setEditingCustomer] = useState<Customer | null>(null);
  const [formName, setFormName] = useState('');
  const [formPhone, setFormPhone] = useState('');
  const [formAddress, setFormAddress] = useState('');
  const [formKasbon, setFormKasbon] = useState('0');
  const [formNotes, setFormNotes] = useState('');

  // Pay Kasbon modal
  const [payTarget, setPayTarget] = useState<Customer | null>(null);
  const [payAmountText, setPayAmountText] = useState('');

  // History modal
  const [historyCustomer, setHistoryCustomer] = useState<Customer | null>(null);
  const [historyFilter, setHistoryFilter] = useState<'ALL' | 'UNPAID'>('ALL');

  // Delete confirm
  const [deleteTarget, setDeleteTarget] = useState<Customer | null>(null);

  const customersBeforeAlphabet = useMemo(() => {
    const q = search.trim().toLowerCase();
    return customers.filter((c) => {
      if (onlyKasbon && c.kasbonBalance <= 0) return false;
      return (
        !q ||
        c.name.toLowerCase().includes(q) ||
        c.phone.toLowerCase().includes(q)
      );
    });
  }, [customers, search, onlyKasbon]);

  const filteredCustomers = useMemo(() => {
    if (alphabetFilter === 'ALL') return customersBeforeAlphabet;
    return customersBeforeAlphabet.filter((c) =>
      matchesAlphabetFilter(c.name, alphabetFilter)
    );
  }, [customersBeforeAlphabet, alphabetFilter]);

  const totalKasbonReceivable = useMemo(
    () => customers.reduce((sum, c) => sum + c.kasbonBalance, 0),
    [customers]
  );

  const customerTransactions = useMemo(() => {
    if (!historyCustomer) return [];
    return transactionsWithItems.filter((tx) => {
      const matchesCust =
        tx.transaction.customerId === historyCustomer.id ||
        tx.transaction.customerName.toLowerCase() ===
          historyCustomer.name.toLowerCase();
      if (!matchesCust) return false;
      if (historyFilter === 'UNPAID') {
        return tx.transaction.status === 'UNPAID';
      }
      return true;
    });
  }, [historyCustomer, transactionsWithItems, historyFilter]);

  const openEditor = (cust: Customer | null) => {
    setEditingCustomer(cust);
    setFormName(cust?.name ?? '');
    setFormPhone(cust?.phone ?? '');
    setFormAddress(cust?.address ?? '');
    setFormKasbon(cust ? String(cust.kasbonBalance) : '0');
    setFormNotes(cust?.notes ?? '');
    setEditorOpen(true);
  };

  const handleSaveCustomer = () => {
    if (!formName.trim()) return;
    saveCustomer({
      existingId: editingCustomer?.id ?? null,
      name: formName,
      phone: formPhone,
      address: formAddress,
      kasbonBalance: parseInt(formKasbon.replace(/\D/g, ''), 10) || 0,
      notes: formNotes,
    });
    setEditorOpen(false);
  };

  const handlePayKasbon = () => {
    if (!payTarget) return;
    const amt = parseInt(payAmountText.replace(/\D/g, ''), 10) || 0;
    if (amt <= 0) return;
    payCustomerKasbon(payTarget.id, amt);
    setPayTarget(null);
  };

  return (
    <div className="mx-auto max-w-5xl space-y-4 p-4 pb-24 lg:p-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-extrabold text-[var(--pos-on-surface)]">
            Pelanggan &amp; Kasbon
          </h2>
          <p className="text-xs text-[var(--pos-on-surface-variant)]">
            Kelola buku pelanggan tetap, riwayat transaksi, dan pelunasan kasbon
          </p>
        </div>

        <button
          type="button"
          onClick={() => openEditor(null)}
          className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] shadow-sm hover:opacity-95"
        >
          <Plus className="h-4 w-4" />
          Tambah Pelanggan
        </button>
      </div>

      {/* Summary Banner */}
      <div className="grid gap-3 sm:grid-cols-2">
        <div className="flex items-center gap-3 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]">
            <Users className="h-5 w-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Total Pelanggan Terdaftar
            </div>
            <div className="font-mono-num text-xl font-black text-[var(--pos-on-surface)]">
              {customers.length}
            </div>
          </div>
        </div>

        <div className="flex items-center gap-3 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-[var(--pos-warning-container)] text-[var(--pos-warning)]">
            <Wallet className="h-5 w-5" />
          </div>
          <div>
            <div className="text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Total Piutang Kasbon Aktif
            </div>
            <div className="font-mono-num text-xl font-black text-[var(--pos-warning)]">
              {formatRupiah(totalKasbonReceivable)}
            </div>
          </div>
        </div>
      </div>

      {/* Filter Row */}
      <div className="space-y-2.5">
        <div className="flex flex-wrap items-center gap-2">
          <div className="relative min-w-[220px] flex-1">
            <Search className="absolute top-3 left-3.5 h-4 w-4 text-[var(--pos-on-surface-variant)]" />
            <input
              type="text"
              placeholder="Cari nama atau nomor HP…"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full rounded-2xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] py-2.5 pr-4 pl-10 text-sm focus:border-[var(--pos-primary)] focus:outline-none"
            />
          </div>
          <button
            type="button"
            onClick={() => setOnlyKasbon((v) => !v)}
            className={`rounded-xl border px-3.5 py-2.5 text-xs font-bold transition ${
              onlyKasbon
                ? 'border-[var(--pos-warning)] bg-[var(--pos-warning-container)] text-[var(--pos-warning)]'
                : 'border-[var(--pos-outline)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)]'
            }`}
          >
            Punya Kasbon Saja
          </button>
        </div>

        <AlphabetFilterBar
          selectedLetter={alphabetFilter}
          onSelectLetter={setAlphabetFilter}
          names={customersBeforeAlphabet.map((c) => c.name)}
          label="Alfabet"
        />
      </div>

      {/* Customer List */}
      {customers.length === 0 ? (
        <div className="flex flex-col items-center justify-center rounded-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-10 text-center">
          <Users className="mb-3 h-10 w-10 text-[var(--pos-primary)]" />
          <h3 className="text-base font-extrabold">Belum Ada Data Pelanggan</h3>
          <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
            Tambahkan pelanggan untuk mencatat metode pembayaran Kasbon atau melihat riwayat belanja.
          </p>
          <button
            type="button"
            onClick={seedStarterCustomers}
            className="mt-4 inline-flex items-center gap-2 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)]"
          >
            <Sparkles className="h-4 w-4" />
            Muat Contoh Pelanggan
          </button>
        </div>
      ) : filteredCustomers.length === 0 ? (
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-8 text-center text-sm text-[var(--pos-on-surface-variant)]">
          <p>Tidak ada pelanggan yang cocok dengan filter saat ini.</p>
          {alphabetFilter !== 'ALL' && (
            <button
              type="button"
              onClick={() => setAlphabetFilter('ALL')}
              className="mt-3 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface-container)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-surface)] hover:border-[var(--pos-primary)]"
            >
              Tampilkan Semua Huruf
            </button>
          )}
        </div>
      ) : (
        <div className="space-y-2.5">
          {filteredCustomers.map((c) => (
            <div
              key={c.id}
              className="flex flex-col justify-between gap-3 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4 sm:flex-row sm:items-center"
            >
              <div className="min-w-0 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h4 className="text-base font-bold text-[var(--pos-on-surface)]">
                    {c.name}
                  </h4>
                  {c.kasbonBalance > 0 ? (
                    <span className="rounded-md bg-[var(--pos-warning-container)] px-2 py-0.5 font-mono-num text-xs font-bold text-[var(--pos-warning)]">
                      Kasbon: {formatRupiah(c.kasbonBalance)}
                    </span>
                  ) : (
                    <span className="rounded-md bg-[var(--pos-success-container)] px-2 py-0.5 text-[11px] font-bold text-[var(--pos-success)]">
                      Lunas
                    </span>
                  )}
                </div>
                <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-[var(--pos-on-surface-variant)]">
                  {c.phone && (
                    <span className="inline-flex items-center gap-1 font-mono-num">
                      <Phone className="h-3 w-3" />
                      {c.phone}
                    </span>
                  )}
                  {c.address && <span>{c.address}</span>}
                </div>
                {c.notes && (
                  <p className="text-xs text-[var(--pos-on-surface-variant)]">
                    Catatan: {c.notes}
                  </p>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-1.5">
                {c.kasbonBalance > 0 && (
                  <button
                    type="button"
                    onClick={() => {
                      setPayTarget(c);
                      setPayAmountText(String(c.kasbonBalance));
                    }}
                    className="inline-flex items-center gap-1 rounded-xl bg-[var(--pos-success-container)] px-3 py-1.5 text-xs font-bold text-[var(--pos-success)] hover:opacity-90"
                  >
                    <Banknote className="h-3.5 w-3.5" />
                    Bayar Kasbon
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => {
                    setHistoryCustomer(c);
                    setHistoryFilter('ALL');
                  }}
                  className="inline-flex items-center gap-1 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface-container)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-surface)] hover:bg-[var(--pos-surface-container-high)]"
                >
                  <History className="h-3.5 w-3.5" />
                  Riwayat
                </button>
                <button
                  type="button"
                  onClick={() => openEditor(c)}
                  className="rounded-xl p-2 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-surface-container)] hover:text-[var(--pos-primary)]"
                  title="Edit pelanggan"
                >
                  <Edit3 className="h-4 w-4" />
                </button>
                {isAdmin && (
                  <button
                    type="button"
                    onClick={() => setDeleteTarget(c)}
                    className="rounded-xl p-2 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                    title="Hapus pelanggan"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Customer Editor Modal */}
      <Modal
        open={editorOpen}
        onClose={() => setEditorOpen(false)}
        title={editingCustomer ? 'Edit Pelanggan' : 'Tambah Pelanggan'}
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
              onClick={handleSaveCustomer}
              disabled={!formName.trim()}
              className="rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] disabled:opacity-40"
            >
              Simpan
            </button>
          </div>
        }
      >
        <div className="space-y-3">
          <div>
            <label className="mb-1 block text-xs font-semibold">Nama *</label>
            <input
              type="text"
              value={formName}
              onChange={(e) => setFormName(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold">Nomor HP</label>
            <input
              type="text"
              value={formPhone}
              onChange={(e) => setFormPhone(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold">Alamat</label>
            <input
              type="text"
              value={formAddress}
              onChange={(e) => setFormAddress(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold">
              Saldo Kasbon Awal / Manual (Rp)
            </label>
            <input
              type="text"
              inputMode="numeric"
              value={formKasbon}
              onChange={(e) => setFormKasbon(e.target.value.replace(/\D/g, ''))}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold">Catatan</label>
            <input
              type="text"
              value={formNotes}
              onChange={(e) => setFormNotes(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
        </div>
      </Modal>

      {/* Pay Kasbon Modal */}
      <Modal
        open={payTarget !== null}
        onClose={() => setPayTarget(null)}
        title={`Bayar Kasbon — ${payTarget?.name ?? ''}`}
        subtitle={
          payTarget
            ? `Sisa Kasbon: ${formatRupiah(payTarget.kasbonBalance)}`
            : undefined
        }
        maxWidthClass="max-w-sm"
        footer={
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setPayTarget(null)}
              className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-4 py-2 text-xs font-semibold"
            >
              Batal
            </button>
            <button
              type="button"
              onClick={handlePayKasbon}
              className="rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)]"
            >
              Catat Pembayaran
            </button>
          </div>
        }
      >
        <div className="space-y-3">
          <input
            type="text"
            inputMode="numeric"
            placeholder="Nominal dibayar (Rp)"
            value={payAmountText}
            onChange={(e) => setPayAmountText(e.target.value.replace(/\D/g, ''))}
            className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-base font-bold"
          />
          {payTarget && (
            <button
              type="button"
              onClick={() => setPayAmountText(String(payTarget.kasbonBalance))}
              className="rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface-container)] px-3 py-1 text-xs font-bold"
            >
              Lunasi Penuh ({formatRupiah(payTarget.kasbonBalance)})
            </button>
          )}
        </div>
      </Modal>

      {/* Customer Transaction History Modal */}
      <Modal
        open={historyCustomer !== null}
        onClose={() => setHistoryCustomer(null)}
        title={`Riwayat — ${historyCustomer?.name ?? ''}`}
        subtitle={`Saldo Kasbon: ${formatRupiah(historyCustomer?.kasbonBalance ?? 0)}`}
        maxWidthClass="max-w-xl"
      >
        <div className="space-y-3">
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setHistoryFilter('ALL')}
              className={`rounded-xl px-3 py-1.5 text-xs font-bold ${
                historyFilter === 'ALL'
                  ? 'bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                  : 'bg-[var(--pos-surface-container)] text-[var(--pos-on-surface)]'
              }`}
            >
              Semua Transaksi
            </button>
            <button
              type="button"
              onClick={() => setHistoryFilter('UNPAID')}
              className={`rounded-xl px-3 py-1.5 text-xs font-bold ${
                historyFilter === 'UNPAID'
                  ? 'bg-[var(--pos-warning)] text-white'
                  : 'bg-[var(--pos-surface-container)] text-[var(--pos-on-surface)]'
              }`}
            >
              Kasbon Belum Lunas
            </button>
          </div>

          {customerTransactions.length === 0 ? (
            <p className="py-6 text-center text-xs text-[var(--pos-on-surface-variant)]">
              Belum ada transaksi untuk pelanggan ini.
            </p>
          ) : (
            <div className="space-y-2">
              {customerTransactions.map((txWith) => {
                const tx = txWith.transaction;
                return (
                  <div
                    key={tx.id}
                    className="flex flex-col justify-between gap-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3 sm:flex-row sm:items-center"
                  >
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-mono-num text-xs font-bold text-[var(--pos-primary)]">
                          {tx.receiptNumber}
                        </span>
                        <TransactionStatusBadge
                          status={tx.status}
                          paymentMethod={tx.paymentMethod}
                        />
                      </div>
                      <div className="mt-1 text-xs font-semibold text-[var(--pos-on-surface)]">
                        {formatConciseTransactionSummary(txWith)}
                      </div>
                      <div className="text-[11px] text-[var(--pos-on-surface-variant)]">
                        {formatDateTime(tx.createdAt)}
                      </div>
                    </div>

                    <div className="flex items-center gap-2">
                      <span className="font-mono-num text-sm font-black">
                        {formatRupiah(tx.totalAmount)}
                      </span>
                      <button
                        type="button"
                        onClick={() => {
                          setHistoryCustomer(null);
                          setLatestReceipt(txWith);
                        }}
                        className="rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-2.5 py-1 text-xs font-bold"
                      >
                        Nota
                      </button>
                      {tx.status === 'UNPAID' && (
                        <button
                          type="button"
                          onClick={() => {
                            setHistoryCustomer(null);
                            openKasbonTransactionForEdit(txWith);
                          }}
                          className="rounded-lg bg-[var(--pos-primary)] px-2.5 py-1 text-xs font-bold text-[var(--pos-on-primary)]"
                        >
                          Lunasi / Edit
                        </button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </Modal>

      <ConfirmDialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) deleteCustomer(deleteTarget.id, deleteTarget.name);
        }}
        title="Hapus Pelanggan?"
        message={`Data pelanggan "${deleteTarget?.name ?? ''}" akan dihapus.`}
        confirmLabel="Hapus"
        destructive
      />
    </div>
  );
};
