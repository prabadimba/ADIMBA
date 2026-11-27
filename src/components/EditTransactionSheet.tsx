import React, { useMemo, useState } from 'react';
import {
  Minus,
  Percent,
  Plus,
  Search,
  Trash2,
  UserCheck,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import {
  EditableTxLineInput,
  PaymentMethod,
  PAYMENT_METHODS_ALL,
  paymentDisplayLabel,
  ProductUnit,
  ProductWithUnits,
  TransactionWithItems,
} from '../types/pos';
import {
  formatRupiah,
  toDateInputValue,
  toTimeInputValue,
} from '../utils/currency';
import { calculateEffectiveDiscount } from '../utils/discount';
import { Modal } from './Modal';

interface DraftLine {
  productId: number;
  productName: string;
  availableUnits: ProductUnit[];
  selectedUnit: ProductUnit;
  quantity: number;
}

interface EditTransactionSheetProps {
  open: boolean;
  existingTransaction: TransactionWithItems | null;
  onClose: () => void;
}

export const EditTransactionSheet: React.FC<EditTransactionSheetProps> = ({
  open,
  existingTransaction,
  onClose,
}) => {
  if (!open) return null;
  return (
    <EditTransactionContent
      key={existingTransaction?.transaction.id ?? 'past-tx'}
      existingTransaction={existingTransaction}
      onClose={onClose}
    />
  );
};

const EditTransactionContent: React.FC<{
  existingTransaction: TransactionWithItems | null;
  onClose: () => void;
}> = ({ existingTransaction, onClose }) => {
  const {
    productsWithUnits,
    customers,
    updateTransaction,
    addPastTransaction,
  } = usePos();

  const isAddPastMode = existingTransaction === null;
  const tx = existingTransaction?.transaction;

  const [lines, setLines] = useState<DraftLine[]>(() => {
    if (!existingTransaction) return [];
    const catalogMap = new Map<number, ProductWithUnits>();
    for (const pw of productsWithUnits) catalogMap.set(pw.product.id, pw);

    return existingTransaction.items.map((item) => {
      const pw = catalogMap.get(item.productId);
      const fallbackUnit: ProductUnit = {
        id: 0,
        productId: item.productId,
        unitName: item.unitName,
        price: item.unitPrice,
        purchasePrice: item.unitPurchasePrice,
        conversionFactor: item.conversionFactor,
      };
      const availableUnits = pw?.units ?? [fallbackUnit];
      const matchedUnit =
        availableUnits.find(
          (u) => u.unitName.toLowerCase() === item.unitName.toLowerCase()
        ) ?? fallbackUnit;
      return {
        productId: item.productId,
        productName: item.productName,
        availableUnits,
        selectedUnit: matchedUnit,
        quantity: item.quantity,
      };
    });
  });

  const [dateStr, setDateStr] = useState(() =>
    toDateInputValue(tx?.createdAt ?? Date.now())
  );
  const [timeStr, setTimeStr] = useState(() =>
    toTimeInputValue(tx?.createdAt ?? Date.now())
  );
  const [customerId, setCustomerId] = useState<number | null>(
    tx?.customerId ?? null
  );
  const [customerName, setCustomerName] = useState(tx?.customerName ?? '');
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>(
    tx?.paymentMethod ?? 'TUNAI'
  );
  const [isTanpaPersenan, setIsTanpaPersenan] = useState(false);
  const [discountText, setDiscountText] = useState(
    tx && tx.discountAmount > 0 ? String(tx.discountAmount) : ''
  );
  const [cashReceivedText, setCashReceivedText] = useState(
    tx && tx.amountReceived > 0 ? String(tx.amountReceived) : ''
  );
  const [notes, setNotes] = useState(tx?.notes ?? '');
  const [showProductPicker, setShowProductPicker] = useState(false);
  const [productSearch, setProductSearch] = useState('');

  const subtotal = useMemo(
    () => lines.reduce((sum, l) => sum + l.selectedUnit.price * l.quantity, 0),
    [lines]
  );

  const manualDiscountNumeric = useMemo(() => {
    const digits = discountText.replace(/\D/g, '');
    return digits ? parseInt(digits, 10) : 0;
  }, [discountText]);

  const effectiveDiscount = useMemo(
    () =>
      calculateEffectiveDiscount(
        subtotal,
        manualDiscountNumeric,
        isTanpaPersenan
      ),
    [subtotal, manualDiscountNumeric, isTanpaPersenan]
  );

  const finalTotal = Math.max(0, subtotal - effectiveDiscount);

  const filteredCatalog = useMemo(() => {
    const q = productSearch.trim().toLowerCase();
    return productsWithUnits.filter(
      (pw) =>
        !q ||
        pw.product.name.toLowerCase().includes(q) ||
        pw.product.sku.toLowerCase().includes(q)
    );
  }, [productsWithUnits, productSearch]);

  const handleSave = () => {
    if (lines.length === 0) return;
    if (paymentMethod === 'KASBON' && customerId == null) return;

    const safeTime = timeStr || '12:00';
    const parsed = dateStr
      ? new Date(`${dateStr}T${safeTime}:00`).getTime()
      : Date.now();
    const resolvedTimestamp = Number.isFinite(parsed) ? parsed : Date.now();

    const payloadLines: EditableTxLineInput[] = lines.map((l) => ({
      productId: l.productId,
      productName: l.productName,
      unitName: l.selectedUnit.unitName,
      conversionFactor: l.selectedUnit.conversionFactor,
      unitPrice: l.selectedUnit.price,
      quantity: l.quantity,
    }));

    const cashNumeric = cashReceivedText.replace(/\D/g, '')
      ? parseInt(cashReceivedText.replace(/\D/g, ''), 10)
      : finalTotal;

    if (isAddPastMode) {
      addPastTransaction({
        lines: payloadLines,
        discountAmount: effectiveDiscount,
        paymentMethod,
        amountReceived: cashNumeric,
        customerId,
        customerName,
        notes,
        createdAt: resolvedTimestamp,
      });
      onClose();
    } else if (existingTransaction) {
      updateTransaction({
        transactionId: existingTransaction.transaction.id,
        lines: payloadLines,
        discountAmount: effectiveDiscount,
        paymentMethod,
        amountReceived: cashNumeric,
        customerId,
        customerName,
        notes,
        newCreatedAt: resolvedTimestamp,
      });
      onClose();
    }
  };

  return (
    <Modal
      open={true}
      onClose={onClose}
      title={
        isAddPastMode
          ? 'Tambah Transaksi Lampau'
          : `Edit Nota ${existingTransaction?.transaction.receiptNumber ?? ''}`
      }
      subtitle="Perubahan item otomatis menyesuaikan stok barang & saldo Kasbon"
      maxWidthClass="max-w-2xl"
      footer={
        <div className="flex items-center justify-between gap-3">
          <div>
            <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
              Total Akhir
            </div>
            <div className="font-mono-num text-lg font-black text-[var(--pos-primary)]">
              {formatRupiah(finalTotal)}
            </div>
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-4 py-2 text-sm font-semibold"
            >
              Batal
            </button>
            <button
              type="button"
              onClick={handleSave}
              disabled={
                lines.length === 0 ||
                (paymentMethod === 'KASBON' && customerId == null)
              }
              className="rounded-xl bg-[var(--pos-primary)] px-5 py-2 text-sm font-bold text-[var(--pos-on-primary)] transition hover:opacity-90 disabled:opacity-40"
            >
              {isAddPastMode ? 'Simpan Transaksi' : 'Simpan Perubahan'}
            </button>
          </div>
        </div>
      }
    >
      <div className="space-y-4">
        {/* Date & Time */}
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Tanggal Transaksi
            </label>
            <input
              type="date"
              value={dateStr}
              onChange={(e) => setDateStr(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Waktu Transaksi
            </label>
            <input
              type="time"
              value={timeStr}
              onChange={(e) => setTimeStr(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
        </div>

        {/* Customer */}
        <div className="grid gap-3 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Pilih Pelanggan Terdaftar
            </label>
            <select
              value={customerId ?? ''}
              onChange={(e) => {
                const idVal = e.target.value ? Number(e.target.value) : null;
                setCustomerId(idVal);
                const found = customers.find((c) => c.id === idVal);
                if (found) setCustomerName(found.name);
              }}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            >
              <option value="">— Pelanggan Umum / Manual —</option>
              {customers.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                  {c.kasbonBalance > 0
                    ? ` (Kasbon: ${formatRupiah(c.kasbonBalance)})`
                    : ''}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Nama di Nota
            </label>
            <input
              type="text"
              placeholder="Pelanggan Umum"
              value={customerName}
              onChange={(e) => {
                setCustomerName(e.target.value);
                if (!e.target.value) setCustomerId(null);
              }}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>
        </div>

        {/* Items Section */}
        <div className="space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold tracking-wider text-[var(--pos-on-surface-variant)] uppercase">
              Daftar Barang ({lines.length})
            </span>
            <button
              type="button"
              onClick={() => setShowProductPicker((v) => !v)}
              className="inline-flex items-center gap-1 rounded-xl bg-[var(--pos-primary-container)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-primary-container)]"
            >
              <Plus className="h-3.5 w-3.5" />
              Tambah Barang
            </button>
          </div>

          {showProductPicker && (
            <div className="space-y-2 rounded-2xl border border-[var(--pos-primary)]/40 bg-[var(--pos-surface-container)] p-3">
              <div className="relative">
                <Search className="absolute top-2.5 left-3 h-4 w-4 text-[var(--pos-on-surface-variant)]" />
                <input
                  type="text"
                  placeholder="Cari produk di katalog…"
                  value={productSearch}
                  onChange={(e) => setProductSearch(e.target.value)}
                  className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] py-2 pr-3 pl-9 text-sm"
                />
              </div>
              <div className="max-h-44 space-y-1.5 overflow-y-auto">
                {filteredCatalog.map((pw) => {
                  const defUnit = pw.units[0];
                  return (
                    <button
                      key={pw.product.id}
                      type="button"
                      onClick={() => {
                        setLines((prev) => [
                          ...prev,
                          {
                            productId: pw.product.id,
                            productName: pw.product.name,
                            availableUnits: pw.units,
                            selectedUnit: defUnit,
                            quantity: 1,
                          },
                        ]);
                        setShowProductPicker(false);
                      }}
                      className="flex w-full items-center justify-between rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] px-3 py-2 text-left text-xs hover:border-[var(--pos-primary)]"
                    >
                      <span className="font-semibold">{pw.product.name}</span>
                      <span className="font-mono-num font-bold text-[var(--pos-primary)]">
                        {formatRupiah(defUnit.price)} / {defUnit.unitName}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          {lines.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[var(--pos-outline)] p-4 text-center text-xs text-[var(--pos-on-surface-variant)]">
              Belum ada barang. Tekan &quot;Tambah Barang&quot; di atas.
            </div>
          ) : (
            <div className="space-y-2">
              {lines.map((line, idx) => (
                <div
                  key={`${line.productId}-${idx}`}
                  className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3"
                >
                  <div className="flex items-start justify-between gap-2">
                    <span className="text-sm font-bold text-[var(--pos-on-surface)]">
                      {line.productName}
                    </span>
                    <button
                      type="button"
                      onClick={() =>
                        setLines((prev) => prev.filter((_, i) => i !== idx))
                      }
                      className="rounded-lg p-1 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                      title="Hapus baris"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                  <div className="mt-2 flex flex-wrap items-center justify-between gap-2">
                    <select
                      value={line.selectedUnit.unitName}
                      onChange={(e) => {
                        const found = line.availableUnits.find(
                          (u) => u.unitName === e.target.value
                        );
                        if (!found) return;
                        setLines((prev) =>
                          prev.map((row, i) =>
                            i === idx ? { ...row, selectedUnit: found } : row
                          )
                        );
                      }}
                      className="rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-2.5 py-1.5 text-xs font-semibold"
                    >
                      {line.availableUnits.map((u) => (
                        <option key={u.unitName} value={u.unitName}>
                          {u.unitName} — {formatRupiah(u.price)}
                        </option>
                      ))}
                    </select>

                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() =>
                          setLines((prev) =>
                            prev.map((row, i) =>
                              i === idx && row.quantity > 1
                                ? { ...row, quantity: row.quantity - 1 }
                                : row
                            )
                          )
                        }
                        disabled={line.quantity <= 1}
                        className="rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] p-1.5 disabled:opacity-40"
                      >
                        <Minus className="h-3.5 w-3.5" />
                      </button>
                      <span className="w-8 text-center font-mono-num text-sm font-bold">
                        {line.quantity}
                      </span>
                      <button
                        type="button"
                        onClick={() =>
                          setLines((prev) =>
                            prev.map((row, i) =>
                              i === idx
                                ? { ...row, quantity: row.quantity + 1 }
                                : row
                            )
                          )
                        }
                        className="rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] p-1.5"
                      >
                        <Plus className="h-3.5 w-3.5" />
                      </button>
                      <span className="ml-2 font-mono-num text-sm font-bold text-[var(--pos-primary)]">
                        {formatRupiah(line.selectedUnit.price * line.quantity)}
                      </span>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Discount */}
        <div className="space-y-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-[var(--pos-on-surface)]">
              Diskon
            </span>
            <button
              type="button"
              onClick={() => setIsTanpaPersenan((v) => !v)}
              className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1 text-xs font-bold transition ${
                isTanpaPersenan
                  ? 'bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                  : 'border border-[var(--pos-outline)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)]'
              }`}
            >
              <Percent className="h-3 w-3" />
              Tanpa Persenan (9%)
            </button>
          </div>
          {isTanpaPersenan ? (
            <p className="text-xs text-[var(--pos-primary)]">
              Diskon otomatis 9% dibulatkan ke bawah:{' '}
              <strong className="font-mono-num">
                -{formatRupiah(effectiveDiscount)}
              </strong>
            </p>
          ) : (
            <input
              type="text"
              inputMode="numeric"
              placeholder="Diskon manual (Rp)"
              value={discountText}
              onChange={(e) =>
                setDiscountText(e.target.value.replace(/\D/g, ''))
              }
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-sm"
            />
          )}
        </div>

        {/* Payment Method */}
        <div className="space-y-2">
          <label className="block text-xs font-bold text-[var(--pos-on-surface-variant)] uppercase">
            Metode Pembayaran
          </label>
          <div className="flex flex-wrap gap-1.5">
            {PAYMENT_METHODS_ALL.map((method) => {
              const selected = paymentMethod === method;
              return (
                <button
                  key={method}
                  type="button"
                  onClick={() => setPaymentMethod(method)}
                  className={`rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                    selected
                      ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                      : 'border-[var(--pos-outline)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)] hover:bg-[var(--pos-surface-container)]'
                  }`}
                >
                  {paymentDisplayLabel(method)}
                </button>
              );
            })}
          </div>
          {paymentMethod === 'KASBON' && customerId == null && (
            <p className="flex items-center gap-1.5 text-xs font-semibold text-[var(--pos-error)]">
              <UserCheck className="h-3.5 w-3.5" />
              Pilih pelanggan terdaftar di atas untuk menggunakan metode Kasbon.
            </p>
          )}
          {paymentMethod === 'TUNAI' && (
            <input
              type="text"
              inputMode="numeric"
              placeholder={`Tunai diterima (default ${formatRupiah(finalTotal)})`}
              value={cashReceivedText}
              onChange={(e) =>
                setCashReceivedText(e.target.value.replace(/\D/g, ''))
              }
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm"
            />
          )}
        </div>

        {/* Notes */}
        <div>
          <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
            Catatan Transaksi (opsional)
          </label>
          <input
            type="text"
            placeholder="Misal: titip kirim sore, pelunasan kasbon…"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
          />
        </div>
      </div>
    </Modal>
  );
};
