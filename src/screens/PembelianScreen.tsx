import React, { useMemo, useState } from 'react';
import {
  ImagePlus,
  Minus,
  PackagePlus,
  Plus,
  Search,
  Trash2,
  Truck,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import {
  Product,
  ProductUnit,
  ProductWithUnits,
  PurchaseLineInput,
  PurchaseWithItems,
} from '../types/pos';
import {
  formatDateOnly,
  formatRupiah,
  formatStockAmount,
  formatUnitRelation,
  toDateInputValue,
} from '../utils/currency';
import { compressImageFileToDataUrl } from '../utils/imageHelper';
import { ConfirmDialog, Modal } from '../components/Modal';

interface RestockDraftLine {
  product: Product;
  units: ProductUnit[];
  selectedUnit: ProductUnit;
  defaultUnitName: string;
  stockScale: number;
  manualFactorText: string;
  unitCostText: string;
  quantity: number;
}

export const PembelianScreen: React.FC = () => {
  const {
    productsWithUnits,
    purchasesWithItems,
    createPurchase,
    deletePurchase,
    showSnackbar,
  } = usePos();

  const [createOpen, setCreateOpen] = useState(false);
  const [previewImage, setPreviewImage] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<PurchaseWithItems | null>(
    null
  );

  // Create form states
  const [supplierName, setSupplierName] = useState('');
  const [dateStr, setDateStr] = useState(() => toDateInputValue(Date.now()));
  const [notes, setNotes] = useState('');
  const [invoiceImagePath, setInvoiceImagePath] = useState('');
  const [draftLines, setDraftLines] = useState<RestockDraftLine[]>([]);
  const [pickerOpen, setPickerOpen] = useState(false);
  const [pickerSearch, setPickerSearch] = useState('');

  const totalAllPurchases = useMemo(
    () => purchasesWithItems.reduce((sum, p) => sum + p.purchase.totalAmount, 0),
    [purchasesWithItems]
  );

  const openCreateSheet = () => {
    setSupplierName('');
    setDateStr(toDateInputValue(Date.now()));
    setNotes('');
    setInvoiceImagePath('');
    setDraftLines([]);
    setPickerOpen(false);
    setPickerSearch('');
    setCreateOpen(true);
  };

  const filteredCatalog = useMemo(() => {
    const q = pickerSearch.trim().toLowerCase();
    return productsWithUnits.filter(
      (pw) =>
        !q ||
        pw.product.name.toLowerCase().includes(q) ||
        pw.product.sku.toLowerCase().includes(q)
    );
  }, [productsWithUnits, pickerSearch]);

  const addDraftLine = (pw: ProductWithUnits) => {
    const u = pw.units[0];
    const defaultCost =
      u.purchasePrice > 0
        ? u.purchasePrice
        : pw.product.purchasePrice > 0
          ? pw.product.purchasePrice
          : Math.trunc((u.price * 8) / 10);
    setDraftLines((prev) => [
      ...prev,
      {
        product: pw.product,
        units: pw.units,
        selectedUnit: u,
        defaultUnitName: u.unitName,
        stockScale: Math.max(1, pw.product.stockScale),
        manualFactorText: String(u.conversionFactor),
        unitCostText: String(defaultCost),
        quantity: 1,
      },
    ]);
    setPickerOpen(false);
  };

  const draftTotalAmount = useMemo(
    () =>
      draftLines.reduce((sum, l) => {
        const cost = parseInt(l.unitCostText.replace(/\D/g, ''), 10) || 0;
        return sum + cost * l.quantity;
      }, 0),
    [draftLines]
  );

  const handleInvoiceImagePick = async (
    e: React.ChangeEvent<HTMLInputElement>
  ) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const dataUrl = await compressImageFileToDataUrl(file, 960, 0.78);
      setInvoiceImagePath(dataUrl);
    } catch (err) {
      showSnackbar(
        err instanceof Error ? err.message : 'Gagal memuat foto faktur'
      );
    }
  };

  const handleSavePurchase = () => {
    if (draftLines.length === 0) return;
    const ts = dateStr
      ? new Date(`${dateStr}T12:00:00`).getTime()
      : Date.now();
    const lines: PurchaseLineInput[] = draftLines.map((l) => ({
      product: l.product,
      unitName: l.selectedUnit.unitName,
      conversionFactor: Math.max(
        1,
        parseInt(l.manualFactorText.replace(/\D/g, ''), 10) ||
          l.selectedUnit.conversionFactor
      ),
      unitCost: parseInt(l.unitCostText.replace(/\D/g, ''), 10) || 0,
      quantity: l.quantity,
    }));
    createPurchase({
      supplierName,
      createdAt: Number.isFinite(ts) ? ts : Date.now(),
      notes,
      lines,
      invoiceImagePath,
    });
    setCreateOpen(false);
  };

  return (
    <div className="mx-auto max-w-5xl space-y-4 p-4 pb-24 lg:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-extrabold text-[var(--pos-on-surface)]">
            Pembelian &amp; Restock Supplier
          </h2>
          <p className="text-xs text-[var(--pos-on-surface-variant)]">
            Restock otomatis menambah stok gudang sesuai konversi satuan &amp; menyimpan bukti foto faktur
          </p>
        </div>

        <button
          type="button"
          onClick={openCreateSheet}
          className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] shadow-sm hover:opacity-95"
        >
          <Plus className="h-4 w-4" />
          Catat Pembelian / Restock
        </button>
      </div>

      {/* Summary */}
      <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4">
        <div className="text-xs font-semibold text-[var(--pos-on-surface-variant)]">
          Total Nilai Pembelian ({purchasesWithItems.length} PO)
        </div>
        <div className="mt-1 font-mono-num text-2xl font-black text-[var(--pos-primary)]">
          {formatRupiah(totalAllPurchases)}
        </div>
      </div>

      {/* Purchase List */}
      {purchasesWithItems.length === 0 ? (
        <div className="flex flex-col items-center justify-center rounded-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-10 text-center">
          <Truck className="mb-3 h-10 w-10 text-[var(--pos-primary)]" />
          <h3 className="text-base font-extrabold">Belum Ada Pembelian</h3>
          <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
            Catat nota masuk dari supplier agar stok barang bertambah secara otomatis.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {purchasesWithItems.map((pw) => {
            const p = pw.purchase;
            return (
              <div
                key={p.id}
                className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4"
              >
                <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-mono-num text-sm font-black text-[var(--pos-primary)]">
                        {p.purchaseNumber}
                      </span>
                      <span className="rounded-md bg-[var(--pos-surface-container)] px-2 py-0.5 text-xs font-bold">
                        {p.supplierName}
                      </span>
                      <span className="text-xs text-[var(--pos-on-surface-variant)]">
                        {formatDateOnly(p.createdAt)}
                      </span>
                    </div>

                    <div className="space-y-0.5 pt-1">
                      {pw.items.map((item) => (
                        <div
                          key={item.id}
                          className="text-xs text-[var(--pos-on-surface)]"
                        >
                          • {item.productName} —{' '}
                          <span className="font-mono-num font-semibold">
                            {item.quantity} {item.unitName}
                          </span>{' '}
                          × {formatRupiah(item.unitCost)} ={' '}
                          <strong className="font-mono-num">
                            {formatRupiah(item.lineTotal)}
                          </strong>
                        </div>
                      ))}
                    </div>

                    {p.notes && (
                      <p className="pt-1 text-xs text-[var(--pos-on-surface-variant)]">
                        Catatan: {p.notes}
                      </p>
                    )}
                  </div>

                  <div className="flex items-center gap-3">
                    {p.invoiceImagePath && (
                      <button
                        type="button"
                        onClick={() => setPreviewImage(p.invoiceImagePath)}
                        className="overflow-hidden rounded-xl border border-[var(--pos-outline)] hover:opacity-90"
                        title="Lihat foto bukti faktur"
                      >
                        <img
                          src={p.invoiceImagePath}
                          alt="Faktur"
                          className="h-12 w-12 object-cover"
                        />
                      </button>
                    )}
                    <div className="text-right">
                      <div className="text-[11px] text-[var(--pos-on-surface-variant)]">
                        Total PO
                      </div>
                      <div className="font-mono-num text-base font-black text-[var(--pos-primary)]">
                        {formatRupiah(p.totalAmount)}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => setDeleteTarget(pw)}
                      className="rounded-xl p-2 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                      title="Hapus pembelian"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Create Purchase Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Catat Pembelian / Restock"
        subtitle="Pilih barang dari katalog, isi harga beli, dan lampirkan bukti faktur"
        maxWidthClass="max-w-2xl"
        footer={
          <div className="flex items-center justify-between gap-3">
            <div>
              <div className="text-[11px] text-[var(--pos-on-surface-variant)]">
                Total Pembelian ({draftLines.length} barang)
              </div>
              <div className="font-mono-num text-lg font-black text-[var(--pos-primary)]">
                {formatRupiah(draftTotalAmount)}
              </div>
            </div>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setCreateOpen(false)}
                className="rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-4 py-2 text-xs font-semibold"
              >
                Batal
              </button>
              <button
                type="button"
                onClick={handleSavePurchase}
                disabled={draftLines.length === 0}
                className="rounded-xl bg-[var(--pos-primary)] px-5 py-2 text-xs font-bold text-[var(--pos-on-primary)] disabled:opacity-40"
              >
                Simpan Restock
              </button>
            </div>
          </div>
        }
      >
        <div className="space-y-4">
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold">
                Nama Supplier / Grosir
              </label>
              <input
                type="text"
                placeholder="Supplier Umum"
                value={supplierName}
                onChange={(e) => setSupplierName(e.target.value)}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold">
                Tanggal Pembelian
              </label>
              <input
                type="date"
                value={dateStr}
                onChange={(e) => setDateStr(e.target.value)}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
              />
            </div>
          </div>

          <div className="flex items-center justify-between">
            <span className="text-xs font-bold text-[var(--pos-on-surface-variant)] uppercase">
              Barang Direstock
            </span>
            <button
              type="button"
              onClick={() => setPickerOpen((v) => !v)}
              className="inline-flex items-center gap-1 rounded-xl bg-[var(--pos-primary-container)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-primary-container)]"
            >
              <PackagePlus className="h-3.5 w-3.5" />
              Pilih Barang
            </button>
          </div>

          {pickerOpen && (
            <div className="space-y-2 rounded-2xl border border-[var(--pos-primary)]/40 bg-[var(--pos-surface-container)] p-3">
              <div className="relative">
                <Search className="absolute top-2.5 left-3 h-4 w-4 text-[var(--pos-on-surface-variant)]" />
                <input
                  type="text"
                  placeholder="Cari barang…"
                  value={pickerSearch}
                  onChange={(e) => setPickerSearch(e.target.value)}
                  className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] py-2 pr-3 pl-9 text-sm"
                />
              </div>
              <div className="max-h-44 space-y-1.5 overflow-y-auto">
                {filteredCatalog.map((pw) => (
                  <button
                    key={pw.product.id}
                    type="button"
                    onClick={() => addDraftLine(pw)}
                    className="flex w-full items-center justify-between rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] px-3 py-2 text-left text-xs hover:border-[var(--pos-primary)]"
                  >
                    <div>
                      <div className="font-bold">{pw.product.name}</div>
                      <div className="text-[11px] text-[var(--pos-on-surface-variant)]">
                        Stok saat ini:{' '}
                        {formatStockAmount(
                          pw.product.stock,
                          pw.product.stockScale
                        )}{' '}
                        {pw.units[0].unitName}
                      </div>
                    </div>
                    <span className="font-mono-num font-bold text-[var(--pos-primary)]">
                      {formatRupiah(pw.units[0].price)}
                    </span>
                  </button>
                ))}
              </div>
            </div>
          )}

          {draftLines.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[var(--pos-outline)] p-4 text-center text-xs text-[var(--pos-on-surface-variant)]">
              Tekan &quot;Pilih Barang&quot; untuk menambahkan barang yang akan direstock.
            </div>
          ) : (
            <div className="space-y-2.5">
              {draftLines.map((line, idx) => {
                const factor =
                  parseInt(line.manualFactorText.replace(/\D/g, ''), 10) ||
                  line.selectedUnit.conversionFactor;
                const unitCost =
                  parseInt(line.unitCostText.replace(/\D/g, ''), 10) || 0;
                const addedBase = line.quantity * Math.max(1, factor);

                return (
                  <div
                    key={`${line.product.id}-${idx}`}
                    className="space-y-2.5 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3"
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-bold">
                        {line.product.name}
                      </span>
                      <button
                        type="button"
                        onClick={() =>
                          setDraftLines((prev) =>
                            prev.filter((_, i) => i !== idx)
                          )
                        }
                        className="rounded-lg p-1 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <select
                        value={line.selectedUnit.unitName}
                        onChange={(e) => {
                          const found = line.units.find(
                            (u) => u.unitName === e.target.value
                          );
                          if (!found) return;
                          setDraftLines((prev) =>
                            prev.map((row, i) =>
                              i === idx
                                ? {
                                    ...row,
                                    selectedUnit: found,
                                    manualFactorText: String(
                                      found.conversionFactor
                                    ),
                                    unitCostText:
                                      found.purchasePrice > 0
                                        ? String(found.purchasePrice)
                                        : row.unitCostText,
                                  }
                                : row
                            )
                          );
                        }}
                        className="rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-2.5 py-1.5 text-xs font-semibold"
                      >
                        {line.units.map((u, uIdx) => {
                          const defFactor =
                            line.units[0]?.conversionFactor ?? line.stockScale;
                          const label =
                            uIdx === 0
                              ? `${u.unitName} (Default)`
                              : `${u.unitName} (${formatUnitRelation(u.conversionFactor, defFactor, u.unitName, line.defaultUnitName)})`;
                          return (
                            <option key={u.unitName} value={u.unitName}>
                              {label}
                            </option>
                          );
                        })}
                      </select>

                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            setDraftLines((prev) =>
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
                            setDraftLines((prev) =>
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
                      </div>
                    </div>

                    <div className="grid grid-cols-2 gap-2">
                      <div>
                        <label className="mb-1 block text-[11px] font-semibold">
                          Konversi/Unit
                        </label>
                        <input
                          type="text"
                          inputMode="numeric"
                          value={line.manualFactorText}
                          onChange={(e) =>
                            setDraftLines((prev) =>
                              prev.map((row, i) =>
                                i === idx
                                  ? {
                                      ...row,
                                      manualFactorText:
                                        e.target.value.replace(/\D/g, ''),
                                    }
                                  : row
                              )
                            )
                          }
                          className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-xs"
                        />
                      </div>
                      <div>
                        <label className="mb-1 block text-[11px] font-semibold">
                          Harga Beli/{line.selectedUnit.unitName} (Rp)
                        </label>
                        <input
                          type="text"
                          inputMode="numeric"
                          value={line.unitCostText}
                          onChange={(e) =>
                            setDraftLines((prev) =>
                              prev.map((row, i) =>
                                i === idx
                                  ? {
                                      ...row,
                                      unitCostText: e.target.value.replace(
                                        /\D/g,
                                        ''
                                      ),
                                    }
                                  : row
                              )
                            )
                          }
                          className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-xs"
                        />
                      </div>
                    </div>

                    <div className="font-mono-num text-xs font-bold text-[var(--pos-success)]">
                      +{formatStockAmount(addedBase, line.stockScale)}{' '}
                      {line.defaultUnitName} • Subtotal:{' '}
                      {formatRupiah(unitCost * line.quantity)}
                    </div>
                  </div>
                );
              })}
            </div>
          )}

          <div>
            <label className="mb-1 block text-xs font-semibold">
              Catatan Pembelian
            </label>
            <input
              type="text"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
            />
          </div>

          {/* Invoice Photo */}
          <div className="flex items-center gap-3 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3">
            <label className="flex h-16 w-16 shrink-0 cursor-pointer items-center justify-center overflow-hidden rounded-xl border border-dashed border-[var(--pos-outline)] bg-[var(--pos-surface)]">
              {invoiceImagePath ? (
                <img
                  src={invoiceImagePath}
                  alt="Bukti faktur"
                  className="h-full w-full object-cover"
                />
              ) : (
                <ImagePlus className="h-6 w-6 text-[var(--pos-primary)]" />
              )}
              <input
                type="file"
                accept="image/*"
                onChange={handleInvoiceImagePick}
                className="hidden"
              />
            </label>
            <div className="min-w-0 flex-1">
              <div className="text-xs font-bold">Foto / Bukti Faktur</div>
              <p className="text-[11px] text-[var(--pos-on-surface-variant)]">
                Opsional. Lampirkan foto nota/faktur dari supplier.
              </p>
              {invoiceImagePath && (
                <button
                  type="button"
                  onClick={() => setInvoiceImagePath('')}
                  className="mt-1 text-xs font-semibold text-[var(--pos-error)] hover:underline"
                >
                  Hapus Foto
                </button>
              )}
            </div>
          </div>
        </div>
      </Modal>

      {/* Invoice Image Preview */}
      <Modal
        open={previewImage !== null}
        onClose={() => setPreviewImage(null)}
        title="Foto / Bukti Faktur"
        maxWidthClass="max-w-lg"
      >
        {previewImage && (
          <img
            src={previewImage}
            alt="Bukti faktur pembelian"
            className="max-h-[70vh] w-full rounded-xl object-contain"
          />
        )}
      </Modal>

      <ConfirmDialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) deletePurchase(deleteTarget.purchase.id);
        }}
        title="Hapus Catatan Pembelian?"
        message={`PO ${deleteTarget?.purchase.purchaseNumber ?? ''} akan dihapus dan stok yang sebelumnya masuk akan dikurangi kembali.`}
        confirmLabel="Hapus PO"
        destructive
      />
    </div>
  );
};
