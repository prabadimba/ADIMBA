import React from 'react';
import {
  BarChart3,
  Copy,
  Share2,
  TrendingDown,
  TrendingUp,
} from 'lucide-react';
import { usePos } from '../store/PosContext';
import {
  paymentDisplayLabel,
  REPORT_PERIOD_LABELS,
  ReportPeriod,
} from '../types/pos';
import { buildSalesReportText, formatRupiah } from '../utils/currency';

export const LaporanScreen: React.FC = () => {
  const {
    storeProfile,
    selectedReportPeriod,
    setSelectedReportPeriod,
    salesAnalytics,
    showSnackbar,
  } = usePos();

  const periods: ReportPeriod[] = ['TODAY', 'SEVEN_DAYS', 'THIRTY_DAYS', 'ALL'];

  const netMarginPct =
    salesAnalytics.totalRevenue > 0
      ? Math.round(
          (salesAnalytics.netProfit / salesAnalytics.totalRevenue) * 100
        )
      : 0;

  const paymentEntries = Object.entries(salesAnalytics.paymentBreakdown) as [
    string,
    number,
  ][];
  const maxPaymentTotal = Math.max(
    1,
    ...paymentEntries.map(([, val]) => val)
  );

  const handleShareOrCopyReport = async () => {
    const text = buildSalesReportText({
      periodLabel: REPORT_PERIOD_LABELS[selectedReportPeriod],
      storeName: storeProfile.storeName,
      revenue: salesAnalytics.totalRevenue,
      txCount: salesAnalytics.completedCount,
      itemsSold: salesAnalytics.totalItemsSold,
      avgBasket: salesAnalytics.averageBasket,
      paymentBreakdown: salesAnalytics.paymentBreakdown as Record<string, number>,
      totalExpenses: salesAnalytics.totalExpenses,
      totalPurchases: salesAnalytics.totalPurchases,
      totalUnpaidKasbon: salesAnalytics.unpaidKasbonTotal,
      totalCogs: salesAnalytics.totalCogs,
      grossProfit: salesAnalytics.grossProfit,
      netProfit: salesAnalytics.netProfit,
    });

    if (navigator.share) {
      try {
        await navigator.share({
          title: `Laporan ${storeProfile.storeName}`,
          text,
        });
        return;
      } catch {
        // fallback to clipboard
      }
    }

    try {
      await navigator.clipboard.writeText(text);
      showSnackbar('Ringkasan laporan disalin ke clipboard');
    } catch {
      showSnackbar('Gagal menyalin laporan');
    }
  };

  return (
    <div className="mx-auto max-w-5xl space-y-5 p-4 pb-24 lg:p-6">
      {/* Header + Period Tabs */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-extrabold text-[var(--pos-on-surface)]">
            Laporan &amp; Laba Rugi
          </h2>
          <p className="text-xs text-[var(--pos-on-surface-variant)]">
            Ringkasan omzet lunas, HPP, laba bersih, metode bayar, dan produk terlaris
          </p>
        </div>

        <button
          type="button"
          onClick={handleShareOrCopyReport}
          className="inline-flex items-center gap-1.5 rounded-xl bg-[var(--pos-primary)] px-4 py-2 text-xs font-bold text-[var(--pos-on-primary)] shadow-sm hover:opacity-95"
        >
          {typeof navigator !== 'undefined' && 'share' in navigator ? (
            <Share2 className="h-3.5 w-3.5" />
          ) : (
            <Copy className="h-3.5 w-3.5" />
          )}
          Bagikan / Salin Laporan
        </button>
      </div>

      {/* Period Filter */}
      <div className="flex flex-wrap gap-1.5">
        {periods.map((p) => {
          const active = selectedReportPeriod === p;
          return (
            <button
              key={p}
              type="button"
              onClick={() => setSelectedReportPeriod(p)}
              className={`rounded-xl border px-3.5 py-2 text-xs font-bold transition ${
                active
                  ? 'border-[var(--pos-primary)] bg-[var(--pos-primary)] text-[var(--pos-on-primary)]'
                  : 'border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] text-[var(--pos-on-surface)] hover:border-[var(--pos-outline)]'
              }`}
            >
              {REPORT_PERIOD_LABELS[p]}
            </button>
          );
        })}
      </div>

      {/* Hero Profit & Revenue Cards */}
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <div className="rounded-2xl border border-[var(--pos-primary)]/30 bg-[var(--pos-primary-container)]/40 p-4">
          <div className="text-xs font-bold text-[var(--pos-on-primary-container)]">
            Omzet Lunas ({salesAnalytics.completedCount} transaksi)
          </div>
          <div className="mt-1 font-mono-num text-2xl font-black text-[var(--pos-primary)]">
            {formatRupiah(salesAnalytics.totalRevenue)}
          </div>
          <div className="mt-1 text-[11px] text-[var(--pos-on-surface-variant)]">
            Rata-rata struk:{' '}
            <strong className="font-mono-num">
              {formatRupiah(salesAnalytics.averageBasket)}
            </strong>
          </div>
        </div>

        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4">
          <div className="text-xs font-semibold text-[var(--pos-on-surface-variant)]">
            Modal Barang (HPP) &amp; Laba Kotor
          </div>
          <div className="mt-1 font-mono-num text-2xl font-black text-[var(--pos-on-surface)]">
            {formatRupiah(salesAnalytics.grossProfit)}
          </div>
          <div className="mt-1 text-[11px] text-[var(--pos-on-surface-variant)]">
            HPP Barang:{' '}
            <strong className="font-mono-num">
              {formatRupiah(salesAnalytics.totalCogs)}
            </strong>
          </div>
        </div>

        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4 sm:col-span-2 lg:col-span-1">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-[var(--pos-on-surface-variant)]">
              Laba Bersih (Gross - Pengeluaran)
            </span>
            {salesAnalytics.netProfit >= 0 ? (
              <TrendingUp className="h-4 w-4 text-[var(--pos-success)]" />
            ) : (
              <TrendingDown className="h-4 w-4 text-[var(--pos-error)]" />
            )}
          </div>
          <div
            className={`mt-1 font-mono-num text-2xl font-black ${
              salesAnalytics.netProfit >= 0
                ? 'text-[var(--pos-success)]'
                : 'text-[var(--pos-error)]'
            }`}
          >
            {formatRupiah(salesAnalytics.netProfit)}
          </div>
          <div className="mt-1 text-[11px] text-[var(--pos-on-surface-variant)]">
            Margin bersih:{' '}
            <strong className="font-mono-num">{netMarginPct}%</strong>
          </div>
        </div>
      </div>

      {/* Secondary KPI Grid */}
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-3.5">
          <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
            Pengeluaran
          </div>
          <div className="mt-1 font-mono-num text-lg font-black text-[var(--pos-error)]">
            {formatRupiah(salesAnalytics.totalExpenses)}
          </div>
        </div>
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-3.5">
          <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
            Pembelian Restock
          </div>
          <div className="mt-1 font-mono-num text-lg font-black text-[var(--pos-on-surface)]">
            {formatRupiah(salesAnalytics.totalPurchases)}
          </div>
        </div>
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-3.5">
          <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
            Kasbon Belum Bayar ({salesAnalytics.unpaidKasbonCount})
          </div>
          <div className="mt-1 font-mono-num text-lg font-black text-[var(--pos-warning)]">
            {formatRupiah(salesAnalytics.unpaidKasbonTotal)}
          </div>
        </div>
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-3.5">
          <div className="text-[11px] font-semibold text-[var(--pos-on-surface-variant)]">
            Item Terjual / Batal
          </div>
          <div className="mt-1 font-mono-num text-lg font-black text-[var(--pos-on-surface)]">
            {salesAnalytics.totalItemsSold}{' '}
            <span className="text-xs font-semibold text-[var(--pos-error)]">
              ({salesAnalytics.voidedCount} batal)
            </span>
          </div>
        </div>
      </div>

      {/* Breakdown & Top Products */}
      <div className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4">
          <div className="mb-3 flex items-center gap-2">
            <BarChart3 className="h-4 w-4 text-[var(--pos-primary)]" />
            <h3 className="text-sm font-extrabold">
              Rincian Metode Pembayaran
            </h3>
          </div>
          {paymentEntries.length === 0 ? (
            <p className="py-6 text-center text-xs text-[var(--pos-on-surface-variant)]">
              Belum ada data pembayaran pada periode ini.
            </p>
          ) : (
            <div className="space-y-3">
              {paymentEntries.map(([method, total]) => {
                const widthPct = Math.max(
                  6,
                  Math.round((total / maxPaymentTotal) * 100)
                );
                return (
                  <div key={method} className="space-y-1">
                    <div className="flex justify-between text-xs font-bold">
                      <span>{paymentDisplayLabel(method)}</span>
                      <span className="font-mono-num">
                        {formatRupiah(total)}
                      </span>
                    </div>
                    <div className="h-2.5 w-full overflow-hidden rounded-full bg-[var(--pos-surface-container)]">
                      <div
                        className="h-full rounded-full bg-[var(--pos-primary)]"
                        style={{ width: `${widthPct}%` }}
                      />
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface)] p-4">
          <h3 className="mb-3 text-sm font-extrabold">
            5 Produk Terlaris (Qty Terjual)
          </h3>
          {salesAnalytics.topProducts.length === 0 ? (
            <p className="py-6 text-center text-xs text-[var(--pos-on-surface-variant)]">
              Belum ada produk terjual pada periode ini.
            </p>
          ) : (
            <div className="space-y-2.5">
              {salesAnalytics.topProducts.map((tp, idx) => (
                <div
                  key={tp.productName}
                  className="flex items-center justify-between gap-2 rounded-xl border border-[var(--pos-outline-variant)] bg-[var(--pos-surface-container)] px-3 py-2"
                >
                  <div className="flex min-w-0 items-center gap-2.5">
                    <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-lg bg-[var(--pos-primary-container)] font-mono-num text-xs font-black text-[var(--pos-on-primary-container)]">
                      {idx + 1}
                    </span>
                    <span className="truncate text-xs font-bold">
                      {tp.productName}
                    </span>
                  </div>
                  <div className="shrink-0 text-right">
                    <div className="font-mono-num text-xs font-black text-[var(--pos-primary)]">
                      {tp.quantitySold} terjual
                    </div>
                    <div className="font-mono-num text-[11px] text-[var(--pos-on-surface-variant)]">
                      {formatRupiah(tp.revenue)}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
