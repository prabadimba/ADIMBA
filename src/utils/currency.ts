import {
  paymentDisplayLabel,
  StoreProfile,
  TransactionWithItems,
  USER_ROLE_META,
} from '../types/pos';

const integerFormatter = new Intl.NumberFormat('id-ID', {
  maximumFractionDigits: 0,
});

const stockDecimalFormatterId = new Intl.NumberFormat('id-ID', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
  useGrouping: false,
});

const stockDecimalFormatterUs = new Intl.NumberFormat('en-US', {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
  useGrouping: false,
});

const dateTimeFormatter = new Intl.DateTimeFormat('id-ID', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
});

const dateOnlyFormatter = new Intl.DateTimeFormat('id-ID', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
});

const timeOnlyFormatter = new Intl.DateTimeFormat('id-ID', {
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
});

export function formatRupiah(amount: number): string {
  const safe = Math.round(amount);
  if (safe < 0) {
    return `-Rp ${integerFormatter.format(Math.abs(safe))}`;
  }
  return `Rp ${integerFormatter.format(safe)}`;
}

export function formatCompactNumber(amount: number): string {
  return integerFormatter.format(Math.round(amount));
}

export function formatStockAmount(rawStock: number, stockScale: number): string {
  const safeScale = Math.max(1, stockScale);
  if (safeScale === 1 || rawStock % safeScale === 0) {
    return String(Math.trunc(rawStock / safeScale));
  }
  return stockDecimalFormatterId.format(rawStock / safeScale);
}

export function formatEditableStockInput(rawStock: number, stockScale: number): string {
  const safeScale = Math.max(1, stockScale);
  if (safeScale === 1 || rawStock % safeScale === 0) {
    return String(Math.trunc(rawStock / safeScale));
  }
  return stockDecimalFormatterUs.format(rawStock / safeScale);
}

export function formatUnitRelation(
  unitFactor: number,
  defaultFactor: number,
  unitName: string,
  defaultUnitName: string
): string {
  const u = Math.max(1, unitFactor);
  const d = Math.max(1, defaultFactor);
  if (u === d) {
    return `1 ${unitName} = 1 ${defaultUnitName}`;
  }
  if (u > d) {
    const ratioText =
      u % d === 0 ? String(Math.trunc(u / d)) : stockDecimalFormatterId.format(u / d);
    return `1 ${unitName} = ${ratioText} ${defaultUnitName}`;
  }
  const ratioText =
    d % u === 0 ? String(Math.trunc(d / u)) : stockDecimalFormatterId.format(d / u);
  return `1 ${defaultUnitName} = ${ratioText} ${unitName}`;
}

export function formatDateTime(millis: number): string {
  return dateTimeFormatter.format(new Date(millis)).replace(',', ' •');
}

export function formatDateOnly(millis: number): string {
  return dateOnlyFormatter.format(new Date(millis));
}

export function formatTimeOnly(millis: number): string {
  return timeOnlyFormatter.format(new Date(millis));
}

export function formatFileStamp(millis: number = Date.now()): string {
  const d = new Date(millis);
  const yyyy = d.getFullYear();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  const hh = String(d.getHours()).padStart(2, '0');
  const min = String(d.getMinutes()).padStart(2, '0');
  return `${yyyy}${mm}${dd}_${hh}${min}`;
}

export function formatReceiptDateCode(millis: number): string {
  const d = new Date(millis);
  const yy = String(d.getFullYear()).slice(-2);
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${yy}${mm}${dd}`;
}

export function toDateInputValue(millis: number): string {
  const d = new Date(millis);
  const yyyy = d.getFullYear();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

export function toTimeInputValue(millis: number): string {
  const d = new Date(millis);
  const hh = String(d.getHours()).padStart(2, '0');
  const min = String(d.getMinutes()).padStart(2, '0');
  return `${hh}:${min}`;
}

export function buildPlainTextReceipt(
  txWithItems: TransactionWithItems,
  profile: StoreProfile
): string {
  const tx = txWithItems.transaction;
  const resolvedCashierName =
    tx.cashierName.trim() ||
    profile.activeUserName.trim() ||
    USER_ROLE_META[profile.activeRole].label;

  const lines: string[] = [];
  lines.push('====================================');
  lines.push(profile.storeName.toLocaleUpperCase('id-ID'));
  if (profile.storeAddress.trim()) lines.push(profile.storeAddress);
  if (profile.storePhone.trim()) {
    lines.push(`Telp: ${profile.storePhone} | Kasir: ${resolvedCashierName}`);
  } else {
    lines.push(`Kasir: ${resolvedCashierName}`);
  }
  lines.push('====================================');
  lines.push('NOTA');
  lines.push(`No. Nota   : ${tx.receiptNumber}`);
  lines.push(`Tanggal    : ${formatDateTime(tx.createdAt)}`);
  lines.push(`Pelanggan  : ${tx.customerName}`);
  lines.push(`Metode     : ${paymentDisplayLabel(tx.paymentMethod)}`);
  lines.push('------------------------------------');
  lines.push('Nama Barang | Qty | Harga | Total');
  lines.push('------------------------------------');
  for (const item of txWithItems.items) {
    lines.push(
      `${item.productName} (${item.unitName}) | ${item.quantity} | ${formatRupiah(item.unitPrice)} | ${formatRupiah(item.lineTotal)}`
    );
  }
  lines.push('------------------------------------');
  lines.push(`Subtotal   : ${formatRupiah(tx.subtotal)}`);
  if (tx.discountAmount > 0) {
    lines.push(`Diskon     : -${formatRupiah(tx.discountAmount)}`);
  }
  lines.push(`TOTAL BAYAR: ${formatRupiah(tx.totalAmount)}`);
  lines.push('====================================');
  lines.push(profile.receiptFooter);
  lines.push('Dicatat offline via ADIMBA POS Retail');
  return lines.join('\n');
}

export function buildSalesReportText(params: {
  periodLabel: string;
  storeName: string;
  revenue: number;
  txCount: number;
  itemsSold: number;
  avgBasket: number;
  paymentBreakdown: Record<string, number>;
  totalExpenses?: number;
  totalPurchases?: number;
  totalUnpaidKasbon?: number;
  totalCogs?: number;
  grossProfit?: number;
  netProfit?: number;
}): string {
  const totalCogs = params.totalCogs ?? 0;
  const totalExpenses = params.totalExpenses ?? 0;
  const totalPurchases = params.totalPurchases ?? 0;
  const totalUnpaidKasbon = params.totalUnpaidKasbon ?? 0;
  const grossProfit = params.grossProfit ?? params.revenue - totalCogs;
  const netProfit = params.netProfit ?? grossProfit - totalExpenses;

  const lines: string[] = [];
  lines.push(`LAPORAN USAHA - ${params.storeName}`);
  lines.push(`Periode: ${params.periodLabel}`);
  lines.push('================================');
  lines.push(`Omzet Lunas       : ${formatRupiah(params.revenue)}`);
  lines.push(`Modal Barang (HPP): ${formatRupiah(totalCogs)}`);
  lines.push(`Laba Kotor        : ${formatRupiah(grossProfit)}`);
  lines.push(`Pengeluaran       : ${formatRupiah(totalExpenses)}`);
  lines.push(`Laba Bersih       : ${formatRupiah(netProfit)}`);
  lines.push(`Piutang Kasbon    : ${formatRupiah(totalUnpaidKasbon)}`);
  lines.push(`Pembelian Restock : ${formatRupiah(totalPurchases)}`);
  lines.push(`Jumlah Transaksi  : ${params.txCount}`);
  lines.push(`Total Item Terjual: ${params.itemsSold}`);
  lines.push(`Rata-rata Struk   : ${formatRupiah(params.avgBasket)}`);
  lines.push('--------------------------------');
  lines.push('Rincian Metode Bayar:');
  for (const [method, total] of Object.entries(params.paymentBreakdown)) {
    if (total > 0) {
      lines.push(`- ${paymentDisplayLabel(method)}: ${formatRupiah(total)}`);
    }
  }
  lines.push('================================');
  lines.push('Dibuat offline oleh ADIMBA POS');
  return lines.join('\n');
}
