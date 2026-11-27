import React from 'react';
import {
  paymentDisplayLabel,
  StoreProfile,
  TransactionWithItems,
  USER_ROLE_META,
} from '../types/pos';
import {
  formatCompactNumber,
  formatDateTime,
  formatRupiah,
} from '../utils/currency';

interface ReceiptPreviewCardProps {
  transactionWithItems: TransactionWithItems;
  storeProfile: StoreProfile;
  printable?: boolean;
}

export const ReceiptPreviewCard: React.FC<ReceiptPreviewCardProps> = ({
  transactionWithItems,
  storeProfile,
  printable = false,
}) => {
  const tx = transactionWithItems.transaction;
  const items = transactionWithItems.items;
  const isUnpaidKasbon = tx.status === 'UNPAID';
  const isVoided = tx.status === 'VOIDED';
  const resolvedCashierName =
    tx.cashierName.trim() ||
    storeProfile.activeUserName.trim() ||
    USER_ROLE_META[storeProfile.activeRole].label;

  return (
    <div
      id={printable ? 'adimba-printable-invoice' : undefined}
      className="relative overflow-hidden rounded-xl border border-slate-300 bg-white p-4 text-slate-900 shadow-sm sm:p-5"
    >
      {/* Diagonal Unpaid Kasbon or Void Watermark */}
      {isUnpaidKasbon && (
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
          <div className="-rotate-[26deg] rounded-xl border-4 border-red-600/30 px-6 py-2 text-center select-none">
            <div className="text-2xl font-black tracking-widest text-red-600/30 sm:text-3xl">
              BELUM BAYAR
            </div>
            <div className="text-sm font-extrabold tracking-widest text-red-600/30">
              KASBON
            </div>
          </div>
        </div>
      )}
      {isVoided && (
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
          <div className="-rotate-[26deg] rounded-xl border-4 border-red-700/35 px-6 py-2 text-center select-none">
            <div className="text-2xl font-black tracking-widest text-red-700/35 sm:text-3xl">
              DIBATALKAN
            </div>
          </div>
        </div>
      )}

      {/* Header */}
      <div className="relative flex items-start justify-between gap-2 border-b-2 border-slate-900 pb-2.5">
        <div className="min-w-0">
          <h3 className="truncate text-base font-black tracking-tight text-slate-950 uppercase">
            {storeProfile.storeName}
          </h3>
          {storeProfile.storeAddress.trim() && (
            <p className="text-[11px] text-slate-700">
              {storeProfile.storeAddress}
            </p>
          )}
          <div className="mt-0.5 flex flex-wrap gap-x-3 text-[11px] font-semibold text-slate-800">
            {storeProfile.storePhone.trim() && (
              <span>Telp: {storeProfile.storePhone}</span>
            )}
            <span>Kasir: {resolvedCashierName}</span>
          </div>
        </div>
        <span className="shrink-0 rounded border border-slate-900 bg-slate-100 px-2 py-0.5 text-xs font-black tracking-wider text-slate-950">
          NOTA
        </span>
      </div>

      {/* Metadata */}
      <div className="relative mt-2.5 grid grid-cols-2 gap-x-2 gap-y-1 text-[11px]">
        <div className="truncate">
          <span className="text-slate-600">No. Nota: </span>
          <span className="font-mono-num font-bold text-slate-950">
            {tx.receiptNumber}
          </span>
        </div>
        <div className="text-right font-mono-num font-semibold text-slate-800">
          {formatDateTime(tx.createdAt)}
        </div>
        <div className="truncate">
          <span className="text-slate-600">Pelanggan: </span>
          <span className="font-bold text-slate-950">{tx.customerName}</span>
        </div>
        <div className="text-right font-bold text-slate-950">
          {paymentDisplayLabel(tx.paymentMethod)}
        </div>
      </div>

      {/* 4-column table */}
      <div className="relative mt-3 overflow-hidden border border-slate-800">
        <table className="w-full border-collapse text-[11px]">
          <thead>
            <tr className="border-b border-slate-800 bg-slate-200/80 text-slate-950">
              <th className="border-r border-slate-400 px-2 py-1.5 text-left font-bold">
                Nama Barang
              </th>
              <th className="w-10 border-r border-slate-400 px-1.5 py-1.5 text-center font-bold">
                Qty
              </th>
              <th className="border-r border-slate-400 px-2 py-1.5 text-right font-bold">
                Harga
              </th>
              <th className="px-2 py-1.5 text-right font-bold">Total</th>
            </tr>
          </thead>
          <tbody>
            {items.map((item) => (
              <tr
                key={item.id}
                className="border-b border-slate-300 last:border-b-0"
              >
                <td className="border-r border-slate-300 px-2 py-1.5 font-semibold text-slate-900">
                  {item.productName}{' '}
                  <span className="font-normal text-slate-600">
                    ({item.unitName})
                  </span>
                </td>
                <td className="border-r border-slate-300 px-1.5 py-1.5 text-center font-mono-num font-bold text-slate-900">
                  {item.quantity}
                </td>
                <td className="border-r border-slate-300 px-2 py-1.5 text-right font-mono-num text-slate-800">
                  {formatCompactNumber(item.unitPrice)}
                </td>
                <td className="px-2 py-1.5 text-right font-mono-num font-bold text-slate-950">
                  {formatCompactNumber(item.lineTotal)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Totals */}
      <div className="relative mt-3 space-y-1 text-xs">
        <div className="flex justify-between text-slate-700">
          <span>Subtotal</span>
          <span className="font-mono-num font-semibold">
            {formatRupiah(tx.subtotal)}
          </span>
        </div>
        {tx.discountAmount > 0 && (
          <div className="flex justify-between text-red-700">
            <span>Diskon</span>
            <span className="font-mono-num font-semibold">
              -{formatRupiah(tx.discountAmount)}
            </span>
          </div>
        )}
        <div className="flex items-center justify-between border border-slate-900 bg-slate-100 px-2.5 py-2 font-black text-slate-950">
          <span className="text-xs sm:text-sm">
            {isUnpaidKasbon ? 'TOTAL KASBON' : 'TOTAL BAYAR'}
          </span>
          <span className="font-mono-num text-sm sm:text-base">
            {formatRupiah(tx.totalAmount)}
          </span>
        </div>

        {tx.paymentMethod === 'TUNAI' && tx.status === 'COMPLETED' && (
          <div className="flex justify-between pt-1 text-[11px] text-slate-600">
            <span>
              Diterima: <strong className="font-mono-num">{formatRupiah(tx.amountReceived)}</strong>
            </span>
            <span>
              Kembalian: <strong className="font-mono-num">{formatRupiah(tx.changeAmount)}</strong>
            </span>
          </div>
        )}
      </div>

      {/* Footer */}
      <div className="relative mt-3 flex items-center justify-between border-t border-slate-400 pt-2 text-[10px] text-slate-600">
        <span className="font-semibold text-slate-800">
          {storeProfile.receiptFooter}
        </span>
        <span>ADIMBA POS</span>
      </div>
    </div>
  );
};
