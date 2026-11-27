import React, { useMemo, useState } from 'react';
import { ImagePlus, Plus, Trash2 } from 'lucide-react';
import { usePos } from '../store/PosContext';
import {
  ProductUnitInput,
  ProductWithUnits,
  UnitConversionDraft,
} from '../types/pos';
import {
  formatEditableStockInput,
  formatUnitRelation,
} from '../utils/currency';
import { compressImageFileToDataUrl } from '../utils/imageHelper';
import { resolveConversionsRelativeToDefault } from '../utils/unitConversion';
import { Modal } from '../components/Modal';

interface UnitDraftRow {
  unitName: string;
  purchasePriceText: string;
  priceText: string;
  conversionValueText: string;
  referenceIndex: number;
  isInverted: boolean;
}

interface ProductEditorSheetProps {
  open: boolean;
  existingProduct: ProductWithUnits | null;
  onClose: () => void;
}

export const ProductEditorSheet: React.FC<ProductEditorSheetProps> = ({
  open,
  existingProduct,
  onClose,
}) => {
  if (!open) return null;
  return (
    <ProductEditorContent
      key={existingProduct?.product.id ?? 'new-product'}
      existingProduct={existingProduct}
      onClose={onClose}
    />
  );
};

const ProductEditorContent: React.FC<{
  existingProduct: ProductWithUnits | null;
  onClose: () => void;
}> = ({ existingProduct, onClose }) => {
  const {
    managedCategories,
    categoryColorsMap,
    saveProduct,
    showSnackbar,
  } = usePos();

  const existing = existingProduct?.product;
  const existingScale = existing ? Math.max(1, existing.stockScale) : 1;

  const [name, setName] = useState(existing?.name ?? '');
  const [sku, setSku] = useState(existing?.sku ?? '');
  const [category, setCategory] = useState(
    existing?.category ?? managedCategories[0]?.categoryName ?? 'Sembako'
  );
  const [stockText, setStockText] = useState(() =>
    existing ? formatEditableStockInput(existing.stock, existingScale) : '10'
  );
  const [minStockText, setMinStockText] = useState(() =>
    existing ? formatEditableStockInput(existing.minStock, existingScale) : '5'
  );
  const [imagePath, setImagePath] = useState(existing?.imagePath ?? '');
  const [submittedAttempt, setSubmittedAttempt] = useState(false);
  const [unitRows, setUnitRows] = useState<UnitDraftRow[]>(() => {
    if (!existingProduct) {
      return [
        {
          unitName: 'Pcs',
          purchasePriceText: '',
          priceText: '',
          conversionValueText: '1',
          referenceIndex: -1,
          isInverted: false,
        },
      ];
    }
    const defaultFactor =
      existingProduct.units[0]?.conversionFactor ?? existingScale;
    return existingProduct.units.map((u, idx) => {
      const resolvedBuy =
        u.purchasePrice > 0
          ? u.purchasePrice
          : existing && existing.purchasePrice > 0
            ? Math.max(
                1,
                Math.round(
                  (existing.purchasePrice * Math.max(1, u.conversionFactor)) /
                    existingScale
                )
              )
            : 0;
      const buyText = resolvedBuy > 0 ? String(resolvedBuy) : '';

      if (idx === 0) {
        return {
          unitName: u.unitName,
          purchasePriceText: buyText,
          priceText: String(u.price),
          conversionValueText: '1',
          referenceIndex: -1,
          isInverted: false,
        };
      }
      const isInv = u.conversionFactor < defaultFactor;
      const ratio = isInv
        ? Math.max(
            1,
            Math.round(defaultFactor / Math.max(1, u.conversionFactor))
          )
        : Math.max(
            1,
            Math.round(u.conversionFactor / Math.max(1, defaultFactor))
          );
      return {
        unitName: u.unitName,
        purchasePriceText: buyText,
        priceText: String(u.price),
        conversionValueText: String(ratio),
        referenceIndex: 0,
        isInverted: isInv,
      };
    });
  });

  const conversionPreview = useMemo(() => {
    const drafts: UnitConversionDraft[] = unitRows.map((row, idx) => ({
      value:
        idx === 0
          ? 1
          : Math.max(1, parseInt(row.conversionValueText || '1', 10) || 1),
      referenceIndex: idx === 0 ? -1 : row.referenceIndex,
      isInverted: idx === 0 ? false : row.isInverted,
    }));
    return resolveConversionsRelativeToDefault(drafts);
  }, [unitRows]);

  const handleImagePick = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const dataUrl = await compressImageFileToDataUrl(file, 512, 0.78);
      setImagePath(dataUrl);
    } catch (err) {
      showSnackbar(
        err instanceof Error ? err.message : 'Gagal memuat foto produk'
      );
    }
  };

  const handleSave = () => {
    setSubmittedAttempt(true);
    if (!name.trim()) {
      showSnackbar('Nama produk wajib diisi');
      return;
    }

    const validUnits: ProductUnitInput[] = [];
    for (let idx = 0; idx < unitRows.length; idx++) {
      const row = unitRows[idx];
      const uName = row.unitName.trim();
      const buyPrice = parseInt(row.purchasePriceText.replace(/\D/g, ''), 10) || 0;
      const sellPrice = parseInt(row.priceText.replace(/\D/g, ''), 10) || 0;

      const hasAnyField =
        idx === 0 ||
        Boolean(uName) ||
        Boolean(row.purchasePriceText.trim()) ||
        Boolean(row.priceText.trim());

      if (!hasAnyField) continue;

      if (!uName) {
        showSnackbar(`Nama Satuan #${idx + 1} wajib diisi`);
        return;
      }
      if (buyPrice <= 0) {
        showSnackbar(
          `Harga beli wajib diisi (> 0) untuk satuan "${uName}"`
        );
        return;
      }
      if (sellPrice <= 0) {
        showSnackbar(
          `Harga jual wajib diisi (> 0) untuk satuan "${uName}"`
        );
        return;
      }

      validUnits.push({
        unitName: uName,
        purchasePrice: buyPrice,
        price: sellPrice,
        conversionFactor: conversionPreview.unitFactors[idx] ?? 1,
      });
    }

    if (validUnits.length === 0) {
      showSnackbar(
        'Minimal Satuan Default harus memiliki nama, harga beli > 0, dan harga jual > 0'
      );
      return;
    }

    const scale = Math.max(1, conversionPreview.stockScale);
    const stockDouble = Math.max(
      0,
      parseFloat(stockText.replace(',', '.')) || 0
    );
    const minStockDouble = Math.max(
      0,
      parseFloat(minStockText.replace(',', '.')) || 0
    );

    const catColorIdx =
      categoryColorsMap[category.trim().toLowerCase()] ?? 0;

    const ok = saveProduct({
      existingId: existingProduct?.product.id ?? null,
      name,
      sku,
      category,
      purchasePrice: validUnits[0].purchasePrice,
      stock: Math.round(stockDouble * scale),
      minStock: Math.round(minStockDouble * scale),
      imagePath,
      colorTagIndex: catColorIdx,
      units: validUnits,
      stockScale: scale,
    });
    if (ok) {
      onClose();
    }
  };

  const defaultUnitName = unitRows[0]?.unitName.trim() || 'Default';

  return (
    <Modal
      open={true}
      onClose={onClose}
      title={existingProduct ? 'Edit Produk' : 'Tambah Produk Baru'}
      subtitle="Atur stok dasar, harga beli & jual per satuan, serta konversi"
      maxWidthClass="max-w-2xl"
      footer={
        <div className="flex justify-end gap-2.5">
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
            className="rounded-xl bg-[var(--pos-primary)] px-5 py-2 text-sm font-bold text-[var(--pos-on-primary)] hover:opacity-90"
          >
            Simpan Produk
          </button>
        </div>
      }
    >
      <div className="space-y-4">
        {/* Image & Basic Info */}
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
          <div className="flex items-center gap-3">
            <label className="flex h-20 w-20 cursor-pointer items-center justify-center overflow-hidden rounded-2xl border border-dashed border-[var(--pos-outline)] bg-[var(--pos-surface-container)] hover:border-[var(--pos-primary)]">
              {imagePath ? (
                <img
                  src={imagePath}
                  alt="Preview"
                  className="h-full w-full object-cover"
                />
              ) : (
                <ImagePlus className="h-6 w-6 text-[var(--pos-primary)]" />
              )}
              <input
                type="file"
                accept="image/*"
                onChange={handleImagePick}
                className="hidden"
              />
            </label>
            {imagePath && (
              <button
                type="button"
                onClick={() => setImagePath('')}
                className="text-xs font-semibold text-[var(--pos-error)] hover:underline"
              >
                Hapus Foto
              </button>
            )}
          </div>

          <div className="grid flex-1 gap-3 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                Nama Barang *
              </label>
              <input
                type="text"
                placeholder="Contoh: Beras Pandan Wangi 5 Kg"
                value={name}
                onChange={(e) => setName(e.target.value)}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                SKU / Barcode
              </label>
              <input
                type="text"
                placeholder="SMB-001"
                value={sku}
                onChange={(e) => setSku(e.target.value.toUpperCase())}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm uppercase"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                Kategori
              </label>
              <input
                list="adimba-categories-datalist"
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-sm"
              />
              <datalist id="adimba-categories-datalist">
                {managedCategories.map((c) => (
                  <option key={c.categoryName} value={c.categoryName} />
                ))}
              </datalist>
            </div>
          </div>
        </div>

        {/* Stock */}
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Stok ({defaultUnitName})
            </label>
            <input
              type="text"
              inputMode="decimal"
              value={stockText}
              onChange={(e) => setStockText(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Stok Min ({defaultUnitName})
            </label>
            <input
              type="text"
              inputMode="decimal"
              value={minStockText}
              onChange={(e) => setMinStockText(e.target.value)}
              className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm"
            />
          </div>
        </div>

        {/* Units & Conversions */}
        <div className="space-y-3 border-t border-[var(--pos-outline-variant)] pt-4">
          <div className="flex items-center justify-between">
            <div>
              <h4 className="text-xs font-bold tracking-wider text-[var(--pos-on-surface-variant)] uppercase">
                Satuan, Harga Beli &amp; Harga Jual
              </h4>
              <p className="text-[11px] text-[var(--pos-on-surface-variant)]">
                Satuan #1 adalah satuan stok dasar. Harga beli wajib diisi untuk setiap satuan.
              </p>
            </div>
            <button
              type="button"
              onClick={() =>
                setUnitRows((prev) => [
                  ...prev,
                  {
                    unitName: '',
                    purchasePriceText: '',
                    priceText: '',
                    conversionValueText: '1',
                    referenceIndex: 0,
                    isInverted: false,
                  },
                ])
              }
              className="inline-flex items-center gap-1 rounded-xl bg-[var(--pos-primary-container)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-primary-container)]"
            >
              <Plus className="h-3.5 w-3.5" />
              Tambah Satuan
            </button>
          </div>

          <div className="space-y-2.5">
            {unitRows.map((row, idx) => {
              const computedFactor = conversionPreview.unitFactors[idx] ?? 1;
              const defaultFactor = conversionPreview.unitFactors[0] ?? 1;
              const buyVal = parseInt(row.purchasePriceText.replace(/\D/g, ''), 10) || 0;
              const sellVal = parseInt(row.priceText.replace(/\D/g, ''), 10) || 0;
              const rowActive =
                idx === 0 ||
                Boolean(row.unitName.trim()) ||
                Boolean(row.purchasePriceText.trim()) ||
                Boolean(row.priceText.trim());
              const buyMissing = submittedAttempt && rowActive && buyVal <= 0;
              const sellMissing = submittedAttempt && rowActive && sellVal <= 0;

              return (
                <div
                  key={idx}
                  className="space-y-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3"
                >
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold text-[var(--pos-primary)]">
                      {idx === 0
                        ? 'Satuan #1 (Default / Stok Dasar)'
                        : `Satuan #${idx + 1}`}
                    </span>
                    <div className="flex items-center gap-2">
                      {buyVal > 0 && sellVal > 0 && (
                        <span
                          className={`font-mono-num text-[11px] font-bold ${
                            sellVal >= buyVal
                              ? 'text-[var(--pos-success)]'
                              : 'text-[var(--pos-error)]'
                          }`}
                        >
                          Laba: Rp {(sellVal - buyVal).toLocaleString('id-ID')}
                        </span>
                      )}
                      {idx > 0 && (
                        <button
                          type="button"
                          onClick={() =>
                            setUnitRows((prev) => prev.filter((_, i) => i !== idx))
                          }
                          className="rounded-lg p-1 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      )}
                    </div>
                  </div>

                  <div className="grid gap-2 sm:grid-cols-3">
                    <div>
                      <label className="mb-1 block text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
                        Nama Satuan *
                      </label>
                      <input
                        type="text"
                        placeholder={
                          idx === 0 ? 'Pcs / Botol / Kg' : 'Dus / Karton / Ecer'
                        }
                        value={row.unitName}
                        onChange={(e) =>
                          setUnitRows((prev) =>
                            prev.map((r, i) =>
                              i === idx ? { ...r, unitName: e.target.value } : r
                            )
                          )
                        }
                        className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-sm"
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
                        Harga Beli (Rp) *
                      </label>
                      <input
                        type="text"
                        inputMode="numeric"
                        placeholder="Wajib > 0"
                        value={row.purchasePriceText}
                        onChange={(e) =>
                          setUnitRows((prev) =>
                            prev.map((r, i) =>
                              i === idx
                                ? {
                                    ...r,
                                    purchasePriceText: e.target.value.replace(
                                      /\D/g,
                                      ''
                                    ),
                                  }
                                : r
                            )
                          )
                        }
                        className={`w-full rounded-xl border bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-sm ${
                          buyMissing
                            ? 'border-[var(--pos-error)]'
                            : 'border-[var(--pos-outline)]'
                        }`}
                      />
                    </div>
                    <div>
                      <label className="mb-1 block text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
                        Harga Jual (Rp) *
                      </label>
                      <input
                        type="text"
                        inputMode="numeric"
                        placeholder="Wajib > 0"
                        value={row.priceText}
                        onChange={(e) =>
                          setUnitRows((prev) =>
                            prev.map((r, i) =>
                              i === idx
                                ? {
                                    ...r,
                                    priceText: e.target.value.replace(/\D/g, ''),
                                  }
                                : r
                            )
                          )
                        }
                        className={`w-full rounded-xl border bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-sm ${
                          sellMissing
                            ? 'border-[var(--pos-error)]'
                            : 'border-[var(--pos-outline)]'
                        }`}
                      />
                    </div>
                  </div>

                  {idx > 0 && (
                    <div className="space-y-2 pt-1">
                      <div className="grid gap-2 sm:grid-cols-3">
                        <div>
                          <label className="mb-1 block text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
                            Nilai Konversi
                          </label>
                          <input
                            type="text"
                            inputMode="numeric"
                            value={row.conversionValueText}
                            onChange={(e) =>
                              setUnitRows((prev) =>
                                prev.map((r, i) =>
                                  i === idx
                                    ? {
                                        ...r,
                                        conversionValueText:
                                          e.target.value.replace(/\D/g, ''),
                                      }
                                    : r
                                )
                              )
                            }
                            className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-xs"
                          />
                        </div>
                        <div>
                          <label className="mb-1 block text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
                            Acuan Satuan
                          </label>
                          <select
                            value={row.referenceIndex}
                            onChange={(e) =>
                              setUnitRows((prev) =>
                                prev.map((r, i) =>
                                  i === idx
                                    ? {
                                        ...r,
                                        referenceIndex: Number(e.target.value),
                                      }
                                    : r
                                )
                              )
                            }
                            className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-2.5 py-1.5 text-xs"
                          >
                            {unitRows.slice(0, idx).map((refRow, rIdx) => (
                              <option key={rIdx} value={rIdx}>
                                {refRow.unitName.trim() || `Satuan #${rIdx + 1}`}
                              </option>
                            ))}
                          </select>
                        </div>
                        <div className="flex items-end">
                          <label className="flex cursor-pointer items-center gap-2 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-xs font-semibold">
                            <input
                              type="checkbox"
                              checked={row.isInverted}
                              onChange={(e) =>
                                setUnitRows((prev) =>
                                  prev.map((r, i) =>
                                    i === idx
                                      ? { ...r, isInverted: e.target.checked }
                                      : r
                                  )
                                )
                              }
                            />
                            <span>Balik (pecahan)</span>
                          </label>
                        </div>
                      </div>
                      {row.unitName.trim() && (
                        <p className="font-mono-num text-[11px] font-semibold text-[var(--pos-tertiary)]">
                          Relasi:{' '}
                          {formatUnitRelation(
                            computedFactor,
                            defaultFactor,
                            row.unitName.trim(),
                            defaultUnitName
                          )}
                        </p>
                      )}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      </div>
    </Modal>
  );
};
