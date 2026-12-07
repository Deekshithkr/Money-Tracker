import { PaymentMethod, escapeHtml, formatMoney } from './models.js';

export function renderDonutChartSvg(categoryAnalytics, totalExpense, currencySymbol, revealed, selectedIndex = -1) {
  if (!categoryAnalytics || categoryAnalytics.length === 0 || totalExpense <= 0) {
    return `
      <div class="empty-state">
        <div class="empty-emoji">🍩</div>
        <div>No expense data for this period yet.</div>
      </div>
    `;
  }

  const size = 220;
  const cx = size / 2;
  const cy = size / 2;
  const radius = 80;
  const strokeWidth = 28;
  const circumference = 2 * Math.PI * radius;

  let offset = 0;
  const slices = categoryAnalytics.map((item, idx) => {
    const fraction = item.totalAmount / totalExpense;
    const dash = Math.max(0, fraction * circumference);
    const gap = Math.max(0, circumference - dash);
    const rotate = (offset / circumference) * 360 - 90;
    offset += dash;
    const isSel = idx === selectedIndex;
    return `
      <circle
        class="donut-slice"
        data-slice-idx="${idx}"
        cx="${cx}" cy="${cy}" r="${radius}"
        fill="transparent"
        stroke="${escapeHtml(item.color)}"
        stroke-width="${isSel ? strokeWidth + 6 : strokeWidth}"
        stroke-dasharray="${dash.toFixed(2)} ${gap.toFixed(2)}"
        transform="rotate(${rotate.toFixed(2)} ${cx} ${cy})"
        style="cursor:pointer;transition:stroke-width 0.18s ease, opacity 0.18s ease;opacity:${selectedIndex >= 0 && !isSel ? '0.45' : '1'}"
      />
    `;
  }).join('');

  const centerItem = selectedIndex >= 0 ? categoryAnalytics[selectedIndex] : null;
  const centerTop = centerItem
    ? `${centerItem.emoji} ${escapeHtml(centerItem.displayName)}`
    : 'Total Spent';
  const centerVal = centerItem
    ? formatMoney(centerItem.totalAmount, currencySymbol, revealed)
    : formatMoney(totalExpense, currencySymbol, revealed);
  const centerPct = centerItem
    ? `${((centerItem.totalAmount / totalExpense) * 100).toFixed(1)}%`
    : `${categoryAnalytics.length} categories`;

  return `
    <div style="display:flex;flex-direction:column;align-items:center;gap:14px;">
      <div style="position:relative;width:${size}px;height:${size}px;">
        <svg viewBox="0 0 ${size} ${size}" width="${size}" height="${size}" role="img" aria-label="Category Spending Donut Chart">
          <circle cx="${cx}" cy="${cy}" r="${radius}" fill="transparent" stroke="var(--surface-elevated)" stroke-width="${strokeWidth}" />
          ${slices}
        </svg>
        <div style="position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;pointer-events:none;padding:28px;text-align:center;">
          <div style="font-size:11px;color:var(--text-secondary);font-weight:700;max-width:120px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${centerTop}</div>
          <div style="font-size:17px;font-weight:800;margin-top:2px;">${centerVal}</div>
          <div style="font-size:11px;color:var(--primary);font-weight:700;">${centerPct}</div>
        </div>
      </div>

      <div style="width:100%;display:flex;flex-direction:column;gap:8px;">
        ${categoryAnalytics.map((item, idx) => {
          const pct = ((item.totalAmount / totalExpense) * 100).toFixed(1);
          const isSel = idx === selectedIndex;
          const catTxs = item.transactions || [];
          return `
            <div class="card-elevated" style="border-color:${isSel ? item.color : 'var(--border)'};padding:9px 12px;">
              <button type="button" data-slice-idx="${idx}" class="row-between" style="width:100%;text-align:left;background:transparent;border:none;padding:0;color:inherit;cursor:pointer;">
                <div class="row-gap" style="gap:8px;min-width:0;">
                  <span style="width:10px;height:10px;border-radius:50%;background:${escapeHtml(item.color)};flex-shrink:0;"></span>
                  <span style="font-size:16px;">${escapeHtml(item.emoji)}</span>
                  <div style="min-width:0;">
                    <div style="font-weight:700;font-size:13px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(item.displayName)}</div>
                    <div style="font-size:10.5px;color:var(--text-secondary);">${catTxs.length} transaction${catTxs.length === 1 ? '' : 's'}</div>
                  </div>
                </div>
                <div class="row-gap" style="gap:8px;flex-shrink:0;">
                  <span class="pill pill-slate">${pct}%</span>
                  <span style="font-weight:800;font-size:13px;">${formatMoney(item.totalAmount, currencySymbol, revealed)}</span>
                </div>
              </button>
              ${catTxs.length > 0 ? `
                <div style="margin-top:8px;padding-top:8px;border-top:1px solid var(--border);display:flex;flex-direction:column;gap:5px;">
                  ${catTxs.map((tx) => {
                    const pm = PaymentMethod[tx.paymentMethod]?.displayName || tx.paymentMethod || 'UPI';
                    const dt = new Date(tx.dateMillis).toLocaleDateString('en-IN', { day: '2-digit', month: 'short' });
                    return `
                      <button type="button" data-action="edit-tx" data-id="${tx.id}" class="row-between" style="width:100%;text-align:left;background:var(--surface);border:1px solid var(--border);border-radius:8px;padding:6px 8px;color:inherit;cursor:pointer;">
                        <div style="min-width:0;padding-right:8px;">
                          <div style="font-size:12px;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHtml(tx.title)}</div>
                          <div style="font-size:10px;color:var(--text-secondary);">${escapeHtml(dt)} • ${escapeHtml(pm)}${tx.bankName ? ` (${escapeHtml(tx.bankName)})` : ''}</div>
                        </div>
                        <span style="font-size:12px;font-weight:700;color:var(--expense);flex-shrink:0;">-${formatMoney(tx.amount, currencySymbol, revealed)}</span>
                      </button>
                    `;
                  }).join('')}
                </div>
              ` : ''}
            </div>
          `;
        }).join('')}
      </div>
    </div>
  `;
}

export function renderTrendBarChartSvg(trendData, currencySymbol, revealed) {
  if (!trendData || trendData.length === 0) return '';
  const maxVal = Math.max(100, ...trendData.flatMap((d) => [d.income, d.expense]));

  return `
    <div>
      <div class="row-gap" style="margin-bottom:12px;font-size:12px;font-weight:700;">
        <span class="row-gap" style="gap:6px;"><span style="width:10px;height:10px;border-radius:3px;background:var(--income);display:inline-block;"></span> Income</span>
        <span class="row-gap" style="gap:6px;"><span style="width:10px;height:10px;border-radius:3px;background:var(--expense);display:inline-block;"></span> Expense</span>
      </div>
      <div style="display:grid;grid-template-columns:repeat(${trendData.length}, 1fr);gap:8px;align-items:end;height:175px;padding-top:16px;">
        ${trendData.map((d) => {
          const incH = Math.max(d.income > 0 ? 6 : 2, Math.round((d.income / maxVal) * 130));
          const expH = Math.max(d.expense > 0 ? 6 : 2, Math.round((d.expense / maxVal) * 130));
          const incLabel = formatMoney(d.income, currencySymbol, revealed);
          const expLabel = formatMoney(d.expense, currencySymbol, revealed);
          return `
            <div title="${escapeHtml(d.monthLabel)} • Income: ${incLabel} | Expense: ${expLabel}" style="display:flex;flex-direction:column;align-items:center;gap:6px;height:100%;justify-content:flex-end;">
              <div style="display:flex;align-items:flex-end;gap:4px;height:134px;">
                <div style="width:14px;height:${incH}px;background:var(--income);border-radius:5px 5px 2px 2px;transition:height 0.3s ease;"></div>
                <div style="width:14px;height:${expH}px;background:var(--expense);border-radius:5px 5px 2px 2px;transition:height 0.3s ease;"></div>
              </div>
              <div style="font-size:11px;font-weight:700;color:var(--text-secondary);">${escapeHtml(d.monthLabel)}</div>
            </div>
          `;
        }).join('')}
      </div>
    </div>
  `;
}
