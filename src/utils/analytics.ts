import {
  Expense,
  PAYMENT_METHODS_ALL,
  PaymentMethod,
  Product,
  ProductWithUnits,
  PurchaseWithItems,
  ReportPeriod,
  SalesAnalytics,
  TopSellingProduct,
  TransactionWithItems,
} from '../types/pos';

function startOfDaysAgo(daysAgo: number, baseMillis: number): number {
  const d = new Date(baseMillis);
  d.setDate(d.getDate() - daysAgo);
  d.setHours(0, 0, 0, 0);
  return d.getTime();
}

export function computeSalesAnalytics(params: {
  allTransactions: TransactionWithItems[];
  allExpenses: Expense[];
  allPurchases: PurchaseWithItems[];
  allProducts: ProductWithUnits[];
  period: ReportPeriod;
  nowMillis?: number;
}): SalesAnalytics {
  const {
    allTransactions,
    allExpenses,
    allPurchases,
    allProducts,
    period,
    nowMillis = Date.now(),
  } = params;

  const threshold =
    period === 'TODAY'
      ? startOfDaysAgo(0, nowMillis)
      : period === 'SEVEN_DAYS'
        ? startOfDaysAgo(6, nowMillis)
        : period === 'THIRTY_DAYS'
          ? startOfDaysAgo(29, nowMillis)
          : 0;

  const productMap = new Map<number, Product>();
  for (const pw of allProducts) {
    productMap.set(pw.product.id, pw.product);
  }

  let totalRevenue = 0;
  let totalCogs = 0;
  let completedCount = 0;
  let voidedCount = 0;
  let unpaidKasbonCount = 0;
  let unpaidKasbonTotal = 0;
  let totalItemsSold = 0;

  const paymentTotals: Partial<Record<PaymentMethod, number>> = {};
  for (const m of PAYMENT_METHODS_ALL) {
    paymentTotals[m] = 0;
  }

  const productAggQty = new Map<string, number>();
  const productAggRev = new Map<string, number>();

  for (const txWithItems of allTransactions) {
    const tx = txWithItems.transaction;
    if (tx.createdAt < threshold) continue;

    if (tx.status === 'VOIDED') {
      voidedCount++;
      continue;
    }
    if (tx.status === 'UNPAID') {
      unpaidKasbonCount++;
      unpaidKasbonTotal += tx.totalAmount;
    } else if (tx.status === 'COMPLETED') {
      completedCount++;
      totalRevenue += tx.totalAmount;
    }

    paymentTotals[tx.paymentMethod] =
      (paymentTotals[tx.paymentMethod] ?? 0) + tx.totalAmount;

    const isCompleted = tx.status === 'COMPLETED';
    for (const item of txWithItems.items) {
      totalItemsSold += item.quantity;
      const key = `${item.productName} (${item.unitName})`;
      productAggQty.set(key, (productAggQty.get(key) ?? 0) + item.quantity);
      productAggRev.set(key, (productAggRev.get(key) ?? 0) + item.lineTotal);

      if (isCompleted) {
        let unitCost = 0;
        if (item.unitPurchasePrice > 0) {
          unitCost = item.unitPurchasePrice;
        } else {
          const prod = productMap.get(item.productId);
          if (prod && prod.purchasePrice > 0) {
            const scale = Math.max(1, prod.stockScale);
            const factor = Math.max(1, item.conversionFactor);
            unitCost = Math.round((prod.purchasePrice * factor) / scale);
          }
        }
        totalCogs += unitCost * item.quantity;
      }
    }
  }

  let totalExpenses = 0;
  for (const exp of allExpenses) {
    if (exp.createdAt >= threshold) totalExpenses += exp.amount;
  }

  let totalPurchases = 0;
  for (const p of allPurchases) {
    if (p.purchase.createdAt >= threshold) totalPurchases += p.purchase.totalAmount;
  }

  const grossProfit = totalRevenue - totalCogs;
  const netProfit = grossProfit - totalExpenses;
  const averageBasket =
    completedCount > 0 ? Math.trunc(totalRevenue / completedCount) : 0;

  const paymentBreakdown: Partial<Record<PaymentMethod, number>> = {};
  for (const [method, val] of Object.entries(paymentTotals) as [
    PaymentMethod,
    number | undefined,
  ][]) {
    if (val && val > 0) {
      paymentBreakdown[method] = val;
    }
  }

  const topProducts: TopSellingProduct[] = Array.from(productAggQty.entries())
    .sort((a, b) => b[1] - a[1])
    .slice(0, 5)
    .map(([productName, quantitySold]) => ({
      productName,
      quantitySold,
      revenue: productAggRev.get(productName) ?? 0,
    }));

  return {
    period,
    totalRevenue,
    totalCogs,
    grossProfit,
    netProfit,
    completedCount,
    voidedCount,
    unpaidKasbonCount,
    unpaidKasbonTotal,
    totalExpenses,
    totalPurchases,
    totalItemsSold,
    averageBasket,
    paymentBreakdown,
    topProducts,
  };
}
