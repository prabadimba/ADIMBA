import React, { useMemo, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Minus,
  PackageOpen,
  Percent,
  Plus,
  Search,
  ShoppingBag,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import {
  PAYMENT_METHODS_ALL,
  paymentDisplayLabel,
  PRODUCT_TAG_PALETTE,
  ProductWithUnits,
} from '../types/pos';
import { formatRupiah, formatStockAmount } from '../utils/currency';
import {
  AlphabetFilterBar,
  matchesAlphabetFilter,
} from '../components/AlphabetFilterBar';
import { Modal } from '../components/Modal';

export const KasirScreen: React.FC = () => {
  const {
    activeRole,
    productsWithUnits,
    categoryColorsMap,
    managedCategories,
    customers,
    kasirSearchQuery,
    setKasirSearchQuery,
    kasirCategoryFilter,
    setKasirCategoryFilter,
    kasirAlphabetFilter,
    setKasirAlphabetFilter,
    cartItems,
    checkoutStep,
    setCheckoutStep,
    discountText,
    setDiscountText,
    isTanpaPersenanDiscount,
    setTanpaPersenanDiscount,
    paymentMethod,
    setPaymentMethod,
    cashReceivedText,
    setCashReceivedText,
    selectedCustomerId,
    customerNameText,
    setCustomerNameText,
    selectCustomerForCheckout,
    transactionNotes,
    setTransactionNotes,
    cartSubtotal,
    cartDiscount,
    cartTotal,
    cartTotalQty,
    addToCart,
    incrementCartItem,
    decrementCartItem,
    removeCartItem,
    clearCart,
    submitCheckout,
    seedStarterCatalog,
  } = usePos();

  const [selectedUnitIdxByProduct, setSelectedUnitIdxByProduct] = useState<
    Record<number, number>
  >({});
  const [mobileCartOpen, setMobileCartOpen] = useState(false);

  const categories = useMemo(() => {
    const set = new Set<string>(['Semua']);
    for (const c of managedCategories) set.add(c.categoryName);
    for (const p of productsWithUnits) set.add(p.product.category);
    return Array.from(set);
  }, [managedCategories, productsWithUnits]);

  const productsBeforeAlphabet = useMemo(() => {
    const q = kasirSearchQuery.trim().toLowerCase();
    return productsWithUnits.filter((pw) => {
      const catMatch =
        kasirCategoryFilter === 'Semua' ||
        pw.product.category.toLowerCase() === kasirCategoryFilter.toLowerCase();
      const queryMatch =
        !q ||
        pw.product.name.toLowerCase().includes(q) ||
        pw.product.sku.toLowerCase().includes(q);
      return catMatch && queryMatch;
    });
  }, [productsWithUnits, kasirSearchQuery, kasirCategoryFilter]);

  const filteredProducts = useMemo(() => {
    if (kasirAlphabetFilter === 'ALL') return productsBeforeAlphabet;
    return productsBeforeAlphabet.filter((pw) =>
      matchesAlphabetFilter(pw.product.name, kasirAlphabetFilter)
    );
  }, [productsBeforeAlphabet, kasirAlphabetFilter]);

  const reservedBaseByProduct = useMemo(() => {
    const map: Record<number, number> = {};
    for (const item of cartItems) {
      const f = Math.max(1, item.selectedUnit.conversionFactor);
      map[item.product.id] = (map[item.product.id] ?? 0) + item.quantity * f;
    }
    return map;
  }, [cartItems]);

  const cashNumeric = useMemo(() => {
    const digits = cashReceivedText.replace(/\D/g, '');
    return digits ? parseInt(digits, 10) : 0;
  }, [cashReceivedText]);

  const changeAmount = Math.max(0, cashNumeric - cartTotal);

  const handleCheckoutSubmit = () => {
    const res = submitCheckout();
    if (res) {
      setMobileCartOpen(false);
    }
  };

  const renderCartAndPaymentPanel = () => (
    <div className="flex h-full flex-col">
      {/* Header */}
      <div className="flex items-center justify-between border-b border-[var(--pos-outline-variant)] px-4 py-3">
        <div className="flex items-center gap-2">
          <ShoppingBag className="h-4 w-4 text-[var(--pos-primary)]" />
          <h3 className="text-sm font-extrabold text-[var(--pos-on-surface)]">
            {checkoutStep === 'CART'
              ? `Keranjang (${cartTotalQty})`
              : 'Pembayaran'}
          </h3>
        </div>
        {cartItems.length > 0 && (
          <button
            type="button"
            onClick={clearCart}
            className="text-xs font-semibold text-[var(--pos-error)] hover:underline"
          >
            Kosongkan
          </button>
        )}
      </div>

      {/* Body */}
      <div className="flex-1 overflow-y-auto p-4">
        {cartItems.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-8 text-center">
            <img
              src="/images/img_empty_cart.jpg"
              alt="Keranjang kosong"
              className="mb-3 h-28 w-28 rounded-2xl border border-[var(--pos-outline-variant)] object-cover opacity-90"
            />
            <p className="text-sm font-bold text-[var(--pos-on-surface)]">
              Keranjang masih kosong
            </p>
            <p className="mt-1 text-xs text-[var(--pos-on-surface-variant)]">
              Ketuk kartu produk di sebelah kiri untuk menambahkan ke transaksi.
            </p>
          </div>
        ) : checkoutStep === 'CART' ? (
          <div className="space-y-2.5">
            {cartItems.map((item) => {
              const lineTotal = item.selectedUnit.price * item.quantity;
              return (
                <div
                  key={`${item.product.id}-${item.selectedUnit.unitName}`}
                  className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <div className="truncate text-sm font-bold text-[var(--pos-on-surface)]">
                        {item.product.name}
                      </div>
                      <div className="font-mono-num text-xs text-[var(--pos-on-surface-variant)]">
                        {formatRupiah(item.selectedUnit.price)} /{' '}
                        {item.selectedUnit.unitName}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        removeCartItem(
                          item.product.id,
                          item.selectedUnit.unitName
                        )
                      }
                      className="rounded-lg p-1 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-error-container)] hover:text-[var(--pos-error)]"
                      aria-label="Hapus item"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>

                  <div className="mt-2.5 flex items-center justify-between">
                    <div className="flex items-center gap-1.5">
                      <button
                        type="button"
                        onClick={() =>
                          decrementCartItem(
                            item.product.id,
                            item.selectedUnit.unitName
                          )
                        }
                        className="flex h-7 w-7 items-center justify-center rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] hover:bg-[var(--pos-surface-container-high)]"
                      >
                        <Minus className="h-3.5 w-3.5" />
                      </button>
                      <span className="w-7 text-center font-mono-num text-sm font-bold">
                        {item.quantity}
                      </span>
                      <button
                        type="button"
                        onClick={() =>
                          incrementCartItem(
                            item.product.id,
                            item.selectedUnit.unitName
                          )
                        }
                        className="flex h-7 w-7 items-center justify-center rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface)] hover:bg-[var(--pos-surface-container-high)]"
                      >
                        <Plus className="h-3.5 w-3.5" />
                      </button>
                    </div>
                    <span className="font-mono-num text-sm font-extrabold text-[var(--pos-primary)]">
                      {formatRupiah(lineTotal)}
                    </span>
                  </div>
                </div>
              );
            })}
          </div>
        ) : (
          <div className="space-y-4">
            <button
              type="button"
              onClick={() => setCheckoutStep('CART')}
              className="inline-flex items-center gap-1.5 text-xs font-bold text-[var(--pos-primary)] hover:underline"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Kembali ke Daftar Barang
            </button>

            {/* Customer */}
            <div className="space-y-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3">
              <label className="block text-xs font-bold text-[var(--pos-on-surface)]">
                Pelanggan
              </label>
              <select
                value={selectedCustomerId ?? ''}
                onChange={(e) => {
                  const idVal = e.target.value ? Number(e.target.value) : null;
                  const found = customers.find((c) => c.id === idVal) ?? null;
                  selectCustomerForCheckout(found);
                }}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 text-xs font-semibold"
              >
                <option value="">— Pelanggan Umum / Tulis Manual —</option>
                {customers.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                    {c.kasbonBalance > 0
                      ? ` (Kasbon ${formatRupiah(c.kasbonBalance)})`
                      : ''}
                  </option>
                ))}
              </select>
              {selectedCustomerId == null && (
                <input
                  type="text"
                  placeholder="Nama pelanggan (opsional)"
                  value={customerNameText}
                  onChange={(e) => setCustomerNameText(e.target.value)}
                  className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-xs"
                />
              )}
            </div>

            {/* Discount */}
            <div className="space-y-2 rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] p-3">
              <div className="flex items-center justify-between gap-2">
                <span className="text-xs font-bold text-[var(--pos-on-surface)]">
                  Diskon
                </span>
                <button
                  type="button"
                  onClick={() =>
                    setTanpaPersenanDiscount(!isTanpaPersenanDiscount)
                  }
                  className={`inline-flex items-center gap-1 rounded-lg px-2.5 py-1 text-[11px] font-bold transition ${
                    isTanpaPersenanDiscount
                      ? 'bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                      : 'border border-[var(--pos-outline)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)]'
                  }`}
                >
                  <Percent className="h-3 w-3" />
                  Tanpa Persenan (9%)
                </button>
              </div>
              {isTanpaPersenanDiscount ? (
                <p className="text-[11px] text-[var(--pos-primary)]">
                  Potongan 9% dibulatkan ke bawah:{' '}
                  <strong className="font-mono-num">
                    -{formatRupiah(cartDiscount)}
                  </strong>
                </p>
              ) : (
                <input
                  type="text"
                  inputMode="numeric"
                  placeholder="Diskon nominal (Rp)"
                  value={discountText}
                  onChange={(e) =>
                    setDiscountText(e.target.value.replace(/\D/g, ''))
                  }
                  className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 font-mono-num text-xs"
                />
              )}
            </div>

            {/* Payment Methods */}
            <div className="space-y-2">
              <label className="block text-xs font-bold text-[var(--pos-on-surface)]">
                Metode Pembayaran
              </label>
              <div className="grid grid-cols-2 gap-1.5">
                {PAYMENT_METHODS_ALL.map((method) => {
                  const active = paymentMethod === method;
                  return (
                    <button
                      key={method}
                      type="button"
                      onClick={() => setPaymentMethod(method)}
                      className={`rounded-xl border px-2.5 py-2 text-xs font-bold transition ${
                        active
                          ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                          : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] text-[var(--pos-on-surface)] hover:border-[var(--pos-outline)]'
                      }`}
                    >
                      {paymentDisplayLabel(method)}
                    </button>
                  );
                })}
              </div>

              {paymentMethod === 'KASBON' && selectedCustomerId == null && (
                <p className="rounded-xl bg-[var(--pos-warning-container)] px-3 py-2 text-[11px] font-semibold text-[var(--pos-warning)]">
                  Metode Kasbon wajib memilih pelanggan terdaftar di atas.
                </p>
              )}

              {paymentMethod === 'TUNAI' && (
                <div className="space-y-2 pt-1">
                  <input
                    type="text"
                    inputMode="numeric"
                    placeholder={`Uang diterima (default ${formatRupiah(cartTotal)})`}
                    value={cashReceivedText}
                    onChange={(e) =>
                      setCashReceivedText(e.target.value.replace(/\D/g, ''))
                    }
                    className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-2 font-mono-num text-sm font-bold"
                  />
                  <div className="flex flex-wrap gap-1.5">
                    {[
                      { label: 'Uang Pas', val: cartTotal },
                      { label: '20.000', val: 20000 },
                      { label: '50.000', val: 50000 },
                      { label: '100.000', val: 100000 },
                    ].map((preset) => (
                      <button
                        key={preset.label}
                        type="button"
                        onClick={() => setCashReceivedText(String(preset.val))}
                        className="rounded-lg border border-[var(--pos-outline)] bg-[var(--pos-surface-container)] px-2.5 py-1 font-mono-num text-[11px] font-bold hover:border-[var(--pos-primary)]"
                      >
                        {preset.label}
                      </button>
                    ))}
                  </div>
                  {cashNumeric > 0 && (
                    <div className="flex justify-between rounded-xl bg-[var(--pos-success-container)] px-3 py-2 text-xs font-bold text-[var(--pos-success)]">
                      <span>Kembalian</span>
                      <span className="font-mono-num">
                        {formatRupiah(changeAmount)}
                      </span>
                    </div>
                  )}
                </div>
              )}
            </div>

            {/* Notes */}
            <div>
              <label className="mb-1 block text-xs font-semibold text-[var(--pos-on-surface-variant)]">
                Catatan Transaksi (opsional)
              </label>
              <input
                type="text"
                placeholder="Catatan internal…"
                value={transactionNotes}
                onChange={(e) => setTransactionNotes(e.target.value)}
                className="w-full rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] px-3 py-1.5 text-xs"
              />
            </div>
          </div>
        )}
      </div>

      {/* Footer Totals + CTA */}
      {cartItems.length > 0 && (
        <div className="space-y-2.5 border-t border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)]/60 p-4">
          <div className="space-y-1 text-xs">
            <div className="flex justify-between text-[var(--pos-on-surface-variant)]">
              <span>Subtotal</span>
              <span className="font-mono-num font-semibold">
                {formatRupiah(cartSubtotal)}
              </span>
            </div>
            {cartDiscount > 0 && (
              <div className="flex justify-between text-[var(--pos-error)]">
                <span>Diskon</span>
                <span className="font-mono-num font-semibold">
                  -{formatRupiah(cartDiscount)}
                </span>
              </div>
            )}
            <div className="flex items-center justify-between pt-1 text-sm font-extrabold text-[var(--pos-on-surface)]">
              <span>Total Tagihan</span>
              <span className="font-mono-num text-lg text-[var(--pos-primary)]">
                {formatRupiah(cartTotal)}
              </span>
            </div>
          </div>

          {checkoutStep === 'CART' ? (
            <button
              type="button"
              onClick={() => setCheckoutStep('PAYMENT')}
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-[var(--pos-primary)] py-3 text-sm font-bold text-[var(--pos-on-primary)] shadow-sm transition hover:opacity-95"
            >
              <span>Lanjut Pembayaran</span>
              <ArrowRight className="h-4 w-4" />
            </button>
          ) : (
            <button
              type="button"
              onClick={handleCheckoutSubmit}
              disabled={
                paymentMethod === 'KASBON' && selectedCustomerId == null
              }
              className="flex w-full items-center justify-center gap-2 rounded-xl bg-[var(--pos-primary)] py-3 text-sm font-bold text-[var(--pos-on-primary)] shadow-sm transition hover:opacity-95 disabled:opacity-40"
            >
              <CheckCircle2 className="h-4 w-4" />
              <span>Bayar &amp; Simpan</span>
            </button>
          )}
        </div>
      )}
    </div>
  );

  return (
    <div className="flex h-full flex-col lg:flex-row lg:overflow-hidden">
      {/* Left: Catalog Area */}
      <div className="flex flex-1 flex-col overflow-hidden p-4 lg:p-5">
        {/* Search + Filter */}
        <div className="space-y-3 pb-4">
          <div className="relative">
            <Search className="absolute top-3 left-3.5 h-4 w-4 text-[var(--pos-on-surface-variant)]" />
            <input
              type="text"
              placeholder="Cari nama produk atau SKU…"
              value={kasirSearchQuery}
              onChange={(e) => setKasirSearchQuery(e.target.value)}
              className="w-full rounded-2xl border border-[var(--pos-outline)] bg-[var(--pos-surface)] py-2.5 pr-10 pl-10 text-sm text-[var(--pos-on-surface)] focus:border-[var(--pos-primary)] focus:outline-none"
            />
            {kasirSearchQuery && (
              <button
                type="button"
                onClick={() => setKasirSearchQuery('')}
                className="absolute top-2.5 right-3 rounded-lg p-1 text-[var(--pos-on-surface-variant)] hover:bg-[var(--pos-surface-container)]"
              >
                <X className="h-4 w-4" />
              </button>
            )}
          </div>

          <div className="flex items-center gap-1.5 overflow-x-auto pb-1">
            {categories.map((cat) => {
              const selected = kasirCategoryFilter === cat;
              const colorIdx = categoryColorsMap[cat.toLowerCase()];
              const dotColor =
                colorIdx != null
                  ? PRODUCT_TAG_PALETTE[colorIdx % PRODUCT_TAG_PALETTE.length]
                  : undefined;

              return (
                <button
                  key={cat}
                  type="button"
                  onClick={() => setKasirCategoryFilter(cat)}
                  className={`inline-flex shrink-0 items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-bold transition ${
                    selected
                      ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                      : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)] hover:border-[var(--pos-outline)]'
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

          <AlphabetFilterBar
            selectedLetter={kasirAlphabetFilter}
            onSelectLetter={setKasirAlphabetFilter}
            names={productsBeforeAlphabet.map((pw) => pw.product.name)}
            label="Alfabet"
          />
        </div>

        {/* Product Grid */}
        <div className="flex-1 overflow-y-auto pb-24 lg:pb-4">
          {productsWithUnits.length === 0 ? (
            <div className="flex flex-col items-center justify-center rounded-3xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-8 text-center">
              <div className="mb-3 flex h-14 w-14 items-center justify-center rounded-2xl bg-[var(--pos-primary-container)] text-[var(--pos-on-primary-container)]">
                <PackageOpen className="h-7 w-7" />
              </div>
              <h3 className="text-base font-extrabold text-[var(--pos-on-surface)]">
                Katalog Produk Masih Kosong
              </h3>
              <p className="mt-1 max-w-md text-xs text-[var(--pos-on-surface-variant)]">
                Tambahkan produk melalui menu Produk atau muat contoh katalog retail untuk langsung mencoba kasir.
              </p>
              {activeRole !== 'KASIR' && (
                <button
                  type="button"
                  onClick={seedStarterCatalog}
                  className="mt-4 inline-flex items-center gap-2 rounded-xl bg-[var(--pos-primary)] px-4 py-2.5 text-xs font-bold text-[var(--pos-on-primary)] shadow-sm hover:opacity-95"
                >
                  <Sparkles className="h-4 w-4" />
                  Muat Contoh Produk Retail
                </button>
              )}
            </div>
          ) : filteredProducts.length === 0 ? (
            <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-8 text-center text-sm text-[var(--pos-on-surface-variant)]">
              <p>Tidak ada produk yang cocok dengan filter saat ini.</p>
              {kasirAlphabetFilter !== 'ALL' && (
                <button
                  type="button"
                  onClick={() => setKasirAlphabetFilter('ALL')}
                  className="mt-3 rounded-xl border border-[var(--pos-outline)] bg-[var(--pos-surface-container)] px-3 py-1.5 text-xs font-bold text-[var(--pos-on-surface)] hover:border-[var(--pos-primary)]"
                >
                  Tampilkan Semua Huruf
                </button>
              )}
            </div>
          ) : (
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-4">
              {filteredProducts.map((pw: ProductWithUnits) => {
                const p = pw.product;
                const unitIdx = Math.min(
                  selectedUnitIdxByProduct[p.id] ?? 0,
                  pw.units.length - 1
                );
                const selectedUnit = pw.units[unitIdx];
                const reserved = reservedBaseByProduct[p.id] ?? 0;
                const remainingBase = Math.max(0, p.stock - reserved);
                const remainingInUnit = Math.trunc(
                  remainingBase / Math.max(1, selectedUnit.conversionFactor)
                );
                const isOut = remainingInUnit <= 0;
                const catColorIdx =
                  categoryColorsMap[p.category.toLowerCase()] ?? p.colorTagIndex;
                const accent =
                  PRODUCT_TAG_PALETTE[catColorIdx % PRODUCT_TAG_PALETTE.length];

                return (
                  <div
                    key={p.id}
                    className={`flex flex-col justify-between rounded-2xl border bg-[var(--pos-surface)] p-3 transition ${
                      isOut
                        ? 'border-[var(--pos-outline-variant)] opacity-60'
                        : 'border-[var(--pos-outline-variant)] hover:border-[var(--pos-primary)]/50 hover:shadow-md'
                    }`}
                  >
                    <div>
                      <div className="flex items-start gap-2.5">
                        {p.imagePath ? (
                          <img
                            src={p.imagePath}
                            alt={p.name}
                            className="h-12 w-12 shrink-0 rounded-xl border border-[var(--pos-outline-variant)] object-cover"
                          />
                        ) : (
                          <div
                            className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl border text-xs font-black"
                            style={{
                              backgroundColor: `${accent}1F`,
                              borderColor: `${accent}66`,
                              color: accent,
                            }}
                          >
                            {p.name.slice(0, 2).toUpperCase()}
                          </div>
                        )}
                        <div className="min-w-0 flex-1">
                          <span
                            className="inline-block rounded-md px-1.5 py-0.5 text-[10px] font-bold"
                            style={{
                              backgroundColor: `${accent}1F`,
                              color: accent,
                            }}
                          >
                            {p.category}
                          </span>
                          <h4 className="mt-1 line-clamp-2 text-xs leading-snug font-bold text-[var(--pos-on-surface)] sm:text-sm">
                            {p.name}
                          </h4>
                        </div>
                      </div>

                      {/* Unit selector if multi-unit */}
                      {pw.units.length > 1 ? (
                        <select
                          value={unitIdx}
                          onChange={(e) =>
                            setSelectedUnitIdxByProduct((prev) => ({
                              ...prev,
                              [p.id]: Number(e.target.value),
                            }))
                          }
                          className="mt-2.5 w-full rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] px-2.5 py-1.5 text-[11px] font-semibold text-[var(--pos-on-surface)]"
                        >
                          {pw.units.map((u, i) => (
                            <option key={u.unitName} value={i}>
                              {u.unitName} — {formatRupiah(u.price)}
                            </option>
                          ))}
                        </select>
                      ) : (
                        <div className="mt-2.5 text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
                          Satuan: {selectedUnit.unitName}
                        </div>
                      )}
                    </div>

                    <div className="mt-3 space-y-2 border-t border-[var(--pos-outline-variant)] pt-2.5">
                      <div className="flex items-center justify-between gap-1">
                        <span className="font-mono-num text-sm font-black text-[var(--pos-primary)]">
                          {formatRupiah(selectedUnit.price)}
                        </span>
                        <span
                          className={`rounded-md px-1.5 py-0.5 font-mono-num text-[10px] font-bold ${
                            isOut
                              ? 'bg-[var(--pos-error-container)] text-[var(--pos-error)]'
                              : remainingBase <= p.minStock
                                ? 'bg-[var(--pos-warning-container)] text-[var(--pos-warning)]'
                                : 'bg-[var(--pos-success-container)] text-[var(--pos-success)]'
                          }`}
                        >
                          Stok:{' '}
                          {unitIdx === 0
                            ? formatStockAmount(remainingBase, p.stockScale)
                            : remainingInUnit}
                        </span>
                      </div>

                      <button
                        type="button"
                        disabled={isOut}
                        onClick={() => addToCart(pw, selectedUnit)}
                        className="flex w-full items-center justify-center gap-1 rounded-xl bg-[var(--pos-primary-container)] py-2 text-xs font-bold text-[var(--pos-on-primary-container)] transition hover:bg-[var(--pos-primary)] hover:text-[var(--pos-on-primary)] disabled:opacity-40"
                      >
                        <Plus className="h-3.5 w-3.5" />
                        {isOut ? 'Habis' : 'Tambah'}
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* Desktop Right Cart & Payment Sidebar */}
      <aside className="hidden w-[360px] shrink-0 border-l border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] lg:flex lg:flex-col xl:w-[400px]">
        {renderCartAndPaymentPanel()}
      </aside>

      {/* Mobile Floating Cart Bar */}
      <div className="fixed right-4 bottom-20 left-4 z-20 lg:hidden">
        <button
          type="button"
          onClick={() => setMobileCartOpen(true)}
          className="flex w-full items-center justify-between rounded-2xl bg-[var(--pos-primary)] px-4 py-3 text-[var(--pos-on-primary)] shadow-xl"
        >
          <div className="flex items-center gap-2.5">
            <ShoppingBag className="h-5 w-5" />
            <div className="text-left">
              <div className="text-xs font-bold">
                Keranjang ({cartTotalQty} item)
              </div>
              <div className="text-[11px] opacity-85">
                {cartItems.length > 0
                  ? 'Ketuk untuk bayar'
                  : 'Belum ada item'}
              </div>
            </div>
          </div>
          <span className="font-mono-num text-base font-black">
            {formatRupiah(cartTotal)}
          </span>
        </button>
      </div>

      {/* Mobile Cart Modal */}
      <Modal
        open={mobileCartOpen}
        onClose={() => setMobileCartOpen(false)}
        maxWidthClass="max-w-md"
      >
        <div className="min-h-[380px]">{renderCartAndPaymentPanel()}</div>
      </Modal>
    </div>
  );
};
