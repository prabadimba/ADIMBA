import React, { useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  Check,
  Download,
  Edit3,
  Minus,
  Package,
  Plus,
  Search,
  Sparkles,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import { PRODUCT_TAG_PALETTE, ProductWithUnits } from '../types/pos';
import { formatRupiah, formatStockAmount } from '../utils/currency';
import { ConfirmDialog } from '../components/Modal';
import { ProductEditorSheet } from './ProductEditorSheet';

export const ProdukScreen: React.FC = () => {
  const {
    activeRole,
    productsWithUnits,
    categoryColorsMap,
    managedCategories,
    produkSearchQuery,
    setProdukSearchQuery,
    produkCategoryFilter,
    setProdukCategoryFilter,
    pendingStockDeltas,
    stageQuickStockDelta,
    discardPendingStockChanges,
    commitPendingStockChanges,
    archiveProduct,
    seedStarterCatalog,
    exportCatalogExcel,
    importCatalogExcel,
  } = usePos();

  const canModify = activeRole !== 'KASIR';
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [editorOpen, setEditorOpen] = useState(false);
  const [editingProduct, setEditingProduct] =
    useState<ProductWithUnits | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<ProductWithUnits | null>(
    null
  );
  const [confirmStockCommitOpen, setConfirmStockCommitOpen] = useState(false);

  const categories = useMemo(() => {
    const set = new Set<string>(['Semua']);
    for (const c of managedCategories) set.add(c.categoryName);
    for (const p of productsWithUnits) set.add(p.product.category);
    return Array.from(set);
  }, [managedCategories, productsWithUnits]);

  const filteredProducts = useMemo(() => {
    const q = produkSearchQuery.trim().toLowerCase();
    return productsWithUnits.filter((pw) => {
      const catMatch =
        produkCategoryFilter === 'Semua' ||
        pw.product.category.toLowerCase() ===
          produkCategoryFilter.toLowerCase();
      const qMatch =
        !q ||
        pw.product.name.toLowerCase().includes(q) ||
        pw.product.sku.toLowerCase().includes(q);
      return catMatch && qMatch;
    });
  }, [productsWithUnits, produkSearchQuery, produkCategoryFilter]);

  const totalProducts = productsWithUnits.length;
  const totalBaseUnits = useMemo(
    () =>
      productsWithUnits.reduce(
        (acc, pw) =>
          acc + Math.trunc(pw.product.stock / Math.max(1, pw.product.stockScale)),
        0
      ),
    [productsWithUnits]
  );
  const lowStockCount = useMemo(
    () =>
      productsWithUnits.filter((pw) => pw.product.stock <= pw.product.minStock)
        .length,
    [productsWithUnits]
  );

  const pendingChangedCount = Object.keys(pendingStockDeltas).length;

  return (
    <div className="mx-auto max-w-6xl space-y-4 p-4 pb-24 lg:p-6">
      {/* Header Row */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-extrabold text-[var(--pos-on-surface)]">
            Manajemen Produk &amp; Stok
          </h2>
          <p className="text-xs text-[var(--pos-on-surface-variant)]">
            {canModify
              ? 'Kelola harga, multi-satuan, stok cepat, dan impor/ekspor Excel'
              : 'Mode lihat-saja untuk akun Kasir'}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={exportCatalogExcel}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-xs font-bold text-[var(--pos-on-surface)] hover:bg-[var(--pos-surface-container)]"
          >
            <Download className="h-3.5 w-3.5 text-[var(--pos-tertiary)]" />
            Export .xlsx
          </button>

          {canModify && (
            <>
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                className="inline-flex items-center gap-1.5 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-xs font-bold text-[var(--pos-on-surface)] hover:bg-[var(--pos-surface-container)]"
              >
                <Upload className="h-3.5 w-3.5 text-[var(--pos-primary)]" />
                Import .xlsx
              </button>
              <input
                ref={fileInputRef}
                type="file"
                accept=".xlsx,.xls"
                className="hidden"
                onChange={async (e) => {
                  const file = e.target.files?.[0];
                  if (file) {
                    await importCatalogExcel(file);
                    e.target.value = '';
                  }
                }}
              />

              <button
                type="button"
                onClick={() => {
                  setEditingProduct(null);
                  setEditorOpen(true);
                }}
                className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] shadow-sm hover:opacity-95"
              >
                <Plus className="h-4 w-4" />
                Tambah Produk
              </button>
            </>
          )}
        </div>
      </div>

      {/* Stat Cards */}
      <div className="grid grid-cols-3 gap-3">
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-3.5">
          <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
            Total Produk
          </div>
          <div className="mt-1 font-mono-num text-2xl font-black text-[var(--pos-on-surface)]">
            {totalProducts}
          </div>
        </div>
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-3.5">
          <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
            Total Unit Stok
          </div>
          <div className="mt-1 font-mono-num text-2xl font-black text-[var(--pos-primary)]">
            {totalBaseUnits}
          </div>
        </div>
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-3.5">
          <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
            Stok Menipis
          </div>
          <div
            className={`mt-1 font-mono-num text-2xl font-black ${
              lowStockCount > 0
                ? 'text-[var(--pos-error)]'
                : 'text-[var(--pos-success)]'
            }`}
          >
            {lowStockCount}
          </div>
        </div>
      </div>

      {/* Pending Quick Stock Banner */}
      {canModify && pendingChangedCount > 0 && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[var(--pos-primary)] bg-[var(--pos-primary-container)] px-4 py-3">
          <div className="flex items-center gap-2 text-xs font-bold text-[var(--pos-on-primary-container)]">
            <AlertTriangle className="h-4 w-4 shrink-0" />
            <span>
              {pendingChangedCount} produk memiliki penyesuaian stok cepat yang belum disimpan.
            </span>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={discardPendingStockChanges}
              className="rounded-xl border border-[var(--pos-primary)]/30 bg-[var(--pos-surface)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-surface)]"
            >
              Batalkan
            </button>
            <button
              type="button"
              onClick={() => setConfirmStockCommitOpen(true)}
              className="inline-flex items-center gap-1 rounded-xl bg-[var(--pos-primary)] px-3.5 py-1.5 text-xs font-bold text-[var(--pos-on-primary)]"
            >
              <Check className="h-3.5 w-3.5" />
              Simpan Perubahan Stok
            </button>
          </div>
        </div>
      )}

      {/* Search & Categories */}
      <div className="space-y-2.5">
        <div className="relative">
          <Search className="absolute top-3 left-3.5 h-4 w-4 text-[var(--pos-on-surface-variant)]" />
          <input
            type="text"
            placeholder="Cari nama produk atau SKU…"
            value={produkSearchQuery}
            onChange={(e) => setProdukSearchQuery(e.target.value)}
            className="w-full rounded-2xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] py-2.5 pr-10 pl-10 text-sm focus:border-[var(--pos-primary)] focus:outline-none"
          />
          {produkSearchQuery && (
            <button
              type="button"
              onClick={() => setProdukSearchQuery('')}
              className="absolute top-2.5 right-3 rounded-lg p-1 text-[var(--pos-on-surface-variant)]"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </div>

        <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
          {categories.map((cat) => {
            const selected = produkCategoryFilter === cat;
            const colorIdx = categoryColorsMap[cat.toLowerCase()];
            const dotColor =
              colorIdx != null
                ? PRODUCT_TAG_PALETTE[colorIdx % PRODUCT_TAG_PALETTE.length]
                : undefined;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setProdukCategoryFilter(cat)}
                className={`inline-flex shrink-0 items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                  selected
                    ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                    : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)]'
                }`}
              >
                {dotColor && !selected && (
                  <span
                    className="h-2 w-2 rounded-full"
                    style={{ backgroundColor: dotColor }}
                  />
                )}
                <span>{cat}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Product Rows */}
      {productsWithUnits.length === 0 ? (
        <div className="flex flex-col items-center justify-center rounded-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-10 text-center">
          <Package className="mb-3 h-10 w-10 text-[var(--pos-primary)]" />
          <h3 className="text-base font-extrabold">Belum Ada Produk</h3>
          <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
            Tambah produk baru, import Excel, atau muat contoh produk retail.
          </p>
          {canModify && (
            <button
              type="button"
              onClick={seedStarterCatalog}
              className="mt-4 inline-flex items-center gap-2 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)]"
            >
              <Sparkles className="h-4 w-4" />
              Muat Contoh Produk Retail
            </button>
          )}
        </div>
      ) : (
        <div className="space-y-2.5">
          {filteredProducts.map((pw) => {
            const p = pw.product;
            const scale = Math.max(1, p.stockScale);
            const pendingDelta = pendingStockDeltas[p.id] ?? 0;
            const effectiveStock = Math.max(0, p.stock + pendingDelta * scale);
            const isOut = effectiveStock <= 0;
            const catColorIdx =
              categoryColorsMap[p.category.toLowerCase()] ?? p.colorTagIndex;
            const accent =
              PRODUCT_TAG_PALETTE[catColorIdx % PRODUCT_TAG_PALETTE.length];

            return (
              <div
                key={p.id}
                className={`flex flex-col justify-between gap-3 rounded-2xl border bg-[var(--pos-surface)] p-3.5 sm:flex-row sm:items-center ${
                  pendingDelta !== 0
                    ? 'border-[var(--pos-primary)]'
                    : isOut
                      ? 'border-[var(--pos-error)]'
                      : 'border-[var(--pos-outline-variant)]'
                }`}
              >
                <div className="flex min-w-0 items-start gap-3">
                  {p.imagePath ? (
                    <img
                      src={p.imagePath}
                      alt={p.name}
                      className="h-13 w-13 shrink-0 rounded-xl border border-[var(--pos-outline-variant)] object-cover"
                    />
                  ) : (
                    <div
                      className="flex h-13 w-13 shrink-0 items-center justify-center rounded-xl border text-sm font-black"
                      style={{
                        backgroundColor: `${accent}1F`,
                        borderColor: `${accent}66`,
                        color: accent,
                      }}
                    >
                      {p.name.slice(0, 2).toUpperCase()}
                    </div>
                  )}

                  <div className="min-w-0">
                    <h4 className="truncate text-sm font-bold text-[var(--pos-on-surface)]">
                      {p.name}
                    </h4>
                    <div className="mt-1 flex flex-wrap items-center gap-2">
                      <span
                        className="rounded-md px-2 py-0.5 text-[10px] font-bold"
                        style={{
                          backgroundColor: `${accent}1F`,
                          color: accent,
                        }}
                      >
                        {p.category}
                      </span>
                      {p.sku && (
                        <span className="font-mono-num text-[11px] text-[var(--pos-on-surface-variant)]">
                          {p.sku}
                        </span>
                      )}
                    </div>

                    <div className="mt-1.5 flex flex-wrap gap-x-3 gap-y-0.5">
                      {pw.units.map((u, idx) => {
                        const factor = Math.max(1, u.conversionFactor);
                        const stockLabel =
                          idx === 0
                            ? `${u.unitName}: ${formatStockAmount(effectiveStock, scale)}`
                            : `${u.unitName}: ${Math.trunc(effectiveStock / factor)}`;
                        return (
                          <span
                            key={u.unitName}
                            className={`font-mono-num text-xs ${
                              isOut
                                ? 'font-bold text-[var(--pos-error)]'
                                : idx === 0
                                  ? 'font-bold text-[var(--pos-primary)]'
                                  : 'text-[var(--pos-on-surface-variant)]'
                            }`}
                          >
                            {stockLabel} · Jual {formatRupiah(u.price)}
                            {canModify && u.purchasePrice > 0
                              ? ` · Beli ${formatRupiah(u.purchasePrice)}`
                              : ''}
                          </span>
                        );
                      })}
                    </div>
                  </div>
                </div>

                {/* Right Controls */}
                <div className="flex items-center justify-between gap-2 sm:justify-end">
                  <div className="flex items-center gap-1.5">
                    {canModify && (
                      <button
                        type="button"
                        disabled={effectiveStock <= 0}
                        onClick={() => stageQuickStockDelta(p.id, -1)}
                        className="flex h-8 w-8 items-center justify-center rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface-container)] hover:bg-[var(--pos-surface-container-high)] disabled:opacity-40"
                        title="Kurangi stok"
                      >
                        <Minus className="h-3.5 w-3.5" />
                      </button>
                    )}

                    <div className="text-center">
                      <span
                        className={`inline-block rounded-lg px-2.5 py-1 font-mono-num text-xs font-bold ${
                          pendingDelta !== 0
                            ? 'bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]'
                            : isOut
                              ? 'bg-[var(--pos-error-container)] text-[var(--pos-error)]'
                              : 'bg-[var(--pos-success-container)] text-[var(--pos-success)]'
                        }`}
                      >
                        {formatStockAmount(effectiveStock, scale)}
                      </span>
                      {pendingDelta !== 0 && (
                        <div className="font-mono-num text-[10px] font-bold text-[var(--pos-primary)]">
                          {pendingDelta > 0
                            ? `+${pendingDelta}`
                            : pendingDelta}
                        </div>
                      )}
                    </div>

                    {canModify && (
                      <button
                        type="button"
                        onClick={() => stageQuickStockDelta(p.id, 1)}
                        className="flex h-8 w-8 items-center justify-center rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface-container)] hover:bg-[var(--pos-surface-container-high)]"
                        title="Tambah stok"
                      >
                        <Plus className="h-3.5 w-3.5" />
                      </button>
                    )}
                  </div>

                  {canModify && (
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() => {
                          setEditingProduct(pw);
                          setEditorOpen(true);
                        }}
                        className="rounded-xl p-2 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-surface-container)] hover:text-[var(--pos-primary)]"
                        title={`Edit ${p.name}`}
                      >
                        <Edit3 className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => setDeleteTarget(pw)}
                        className="rounded-xl p-2 text-[var(--pos-error)] hover:bg-[var(--pos-error-container)]"
                        title={`Hapus ${p.name}`}
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}

      <ProductEditorSheet
        open={editorOpen}
        existingProduct={editingProduct}
        onClose={() => setEditorOpen(false)}
      />

      <ConfirmDialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        onConfirm={() => {
          if (deleteTarget) {
            archiveProduct(deleteTarget.product.id, deleteTarget.product.name);
          }
        }}
        title="Hapus Produk?"
        message={`Produk "${deleteTarget?.product.name ?? ''}" akan dihapus dari katalog aktif. Riwayat transaksi lama tetap aman.`}
        confirmLabel="Hapus Produk"
        destructive
      />

      <ConfirmDialog
        open={confirmStockCommitOpen}
        onClose={() => setConfirmStockCommitOpen(false)}
        onConfirm={commitPendingStockChanges}
        title="Simpan Penyesuaian Stok?"
        message={`Simpan perubahan stok untuk ${pendingChangedCount} produk yang disesuaikan?`}
        confirmLabel="Simpan Stok"
      />
    </div>
  );
};
