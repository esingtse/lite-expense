import { useState } from 'react';
import type { AppState } from '../types';
import { currentMonth, formatMoney, recordsInMonth, recordsInYear, summarize } from '../utils';
import { Card, YearPickerModal } from '../components/ui';
import { Icon } from '../components/icons';

interface MonthlyProps {
  state: AppState;
  month: string;
  onMonthChange: (month: string) => void;
  onSelectMonth: (month: string) => void;
}

export function Monthly({ state, month, onMonthChange, onSelectMonth }: MonthlyProps) {
  const [yearPickerOpen, setYearPickerOpen] = useState(false);
  const year = Number(month.slice(0, 4));
  const yearRecords = recordsInYear(state.records, year);
  const yearSummary = summarize(yearRecords);
  const thisMonth = currentMonth();
  const months = Array.from({ length: 12 }, (_, index) => {
    const key = `${year}-${String(index + 1).padStart(2, '0')}`;
    const records = recordsInMonth(yearRecords, key);
    return { key, summary: summarize(records), count: records.length };
  });
  const maxExpense = Math.max(...months.map((item) => item.summary.expense), 0);

  return (
    <div className="page monthly-page">
      <div className="page-title">
        <h1>月账单</h1>
        <p>按月回顾，掌握全年收支节奏</p>
      </div>

      <section className="monthly-hero">
        <div className="monthly-hero-head">
          <button type="button" className="month-label" onClick={() => setYearPickerOpen(true)}>
            {year}年
            <Icon name="chevron-down" size={16} />
          </button>
          <span className="monthly-hero-spacer" />
          {year === Number(thisMonth.slice(0, 4)) ? (
            <span className="hero-count">{yearRecords.length} 笔</span>
          ) : (
            <button type="button" className="header-pill" onClick={() => onMonthChange(thisMonth)}>
              回到今年
            </button>
          )}
        </div>
        <p className="hero-label">年度结余</p>
        <div className="hero-amount">
          <span>{yearSummary.balance < 0 ? '-¥' : '¥'}</span>
          <strong>{formatMoney(yearSummary.balance)}</strong>
        </div>
        <div className="header-stats">
          <div className="glass-stat">
            <small>年收入</small>
            <strong>¥{formatMoney(yearSummary.income)}</strong>
          </div>
          <div className="glass-stat">
            <small>年支出</small>
            <strong>¥{formatMoney(yearSummary.expense)}</strong>
          </div>
        </div>
      </section>

      <div className="list-heading">
        <h2>逐月明细</h2>
        <span>点击月份查看账单</span>
      </div>
      <Card className="monthly-card">
        {months.map((item, index) => {
          const [, monthValue] = item.key.split('-').map(Number);
          const current = item.key === thisMonth;
          const fraction = maxExpense > 0 ? Math.max(Math.min(item.summary.expense / maxExpense, 1), 0) * 100 : 0;
          return (
            <button
              type="button"
              key={item.key}
              className={`monthly-row ${current ? 'current' : ''}`}
              onClick={() => onSelectMonth(item.key)}
            >
              <div className="monthly-row-top">
                <span className="monthly-row-title">
                  {monthValue}月
                  {current && <em>本月</em>}
                </span>
                <span className={`monthly-row-balance ${item.summary.balance < 0 ? 'negative' : ''}`}>
                  {item.summary.balance < 0 ? '-¥' : '¥'}{formatMoney(item.summary.balance)}
                  <Icon name="chevron-right" size={17} />
                </span>
              </div>
              <div className="monthly-row-sub">
                <span>收入 ¥{formatMoney(item.summary.income)}</span>
                <span>支出 ¥{formatMoney(item.summary.expense)}</span>
                <span>{item.count} 笔</span>
              </div>
              <div className="monthly-bar">
                <i className={current ? 'current' : ''} style={{ width: `${fraction}%` }} />
              </div>
              {index < months.length - 1 && <span className="monthly-divider" />}
            </button>
          );
        })}
      </Card>
      <p className="list-footer">
        年收入 ¥{formatMoney(yearSummary.income)} · 年支出 ¥{formatMoney(yearSummary.expense)} · 年结余 ¥{formatMoney(yearSummary.balance)}
      </p>

      <YearPickerModal
        open={yearPickerOpen}
        selected={year}
        onClose={() => setYearPickerOpen(false)}
        onSelect={(value) => onMonthChange(`${value}-${month.slice(5, 7)}`)}
      />
    </div>
  );
}
