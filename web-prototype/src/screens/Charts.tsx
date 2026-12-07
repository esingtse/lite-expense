import { useEffect, useState } from 'react';
import type { AppState, ChartScope, TxType } from '../types';
import {
  categoryStats,
  currentMonth,
  formatMoney,
  monthLabel,
  monthlySeries,
  recordsInMonth,
  recordsInYear,
} from '../utils';
import { Card, useSwipe, YearPickerModal } from '../components/ui';
import { DonutChart, LineChart, RankingRow } from '../components/Charts';
import { Icon } from '../components/icons';

interface ChartsProps {
  state: AppState;
  month: string;
  onMonthChange: (month: string) => void;
  onOpenMonthPicker: () => void;
  onOpenCategory: (categoryId: string, scope: ChartScope, month: string) => void;
}

export function Charts({
  state,
  month,
  onMonthChange,
  onOpenMonthPicker,
  onOpenCategory,
}: ChartsProps) {
  const [type, setType] = useState<TxType>('expense');
  const [scope, setScope] = useState<ChartScope>('month');
  const [activeTrendMonth, setActiveTrendMonth] = useState<number | null>(null);
  const [selectedSlice, setSelectedSlice] = useState<number | null>(null);
  const [yearPickerOpen, setYearPickerOpen] = useState(false);
  const thisMonth = currentMonth();
  const year = Number(month.slice(0, 4));

  const periodRecords =
    scope === 'month' ? recordsInMonth(state.records, month) : recordsInYear(state.records, year);
  const stats = categoryStats(periodRecords, state.categories, type);
  const total = stats.reduce((sum, item) => sum + item.amount, 0);
  const recordCount = periodRecords.filter((item) => item.type === type).length;
  const expenseSeries = monthlySeries(state.records, year, 'expense');
  const incomeSeries = monthlySeries(state.records, year, 'income');
  const yearExpenseTotal = expenseSeries.reduce((sum, value) => sum + value, 0);
  const yearIncomeTotal = incomeSeries.reduce((sum, value) => sum + value, 0);
  const isCurrent = scope === 'month' ? month === thisMonth : year === Number(thisMonth.slice(0, 4));
  const swipe = useSwipe(
    () => setType('income'),
    () => setType('expense'),
  );

  useEffect(() => {
    setActiveTrendMonth(null);
  }, [month, scope]);

  useEffect(() => {
    setSelectedSlice(null);
  }, [month, scope, type]);

  return (
    <div className="page charts-page">
      <div className="page-title">
        <h1>图表</h1>
        <p>{type === 'expense' ? '看看钱都花在了哪里' : '收入来源一目了然'}</p>
      </div>

      <Card className="chart-controls">
        <div className="segmented">
          {([
            ['month', '月度'],
            ['year', '年度'],
          ] as const).map(([value, label]) => (
            <button
              key={value}
              type="button"
              className={`segment ${scope === value ? 'active' : ''}`}
              onClick={() => setScope(value)}
            >
              {label}
            </button>
          ))}
        </div>
        <div className="period-row">
          <button
            type="button"
            className="period-label clickable"
            onClick={() => {
              if (scope === 'month') onOpenMonthPicker();
              else setYearPickerOpen(true);
            }}
          >
            {scope === 'month' ? monthLabel(month) : `${year}年`}
            <Icon name="chevron-down" size={16} />
          </button>
        </div>
        {!isCurrent && (
          <button
            type="button"
            className="back-current"
            onClick={() => onMonthChange(thisMonth)}
          >
            回到本月
          </button>
        )}
      </Card>

      <div className="type-tabs-row">
        <button type="button" className={`type-tab ${type === 'expense' ? 'active expense' : ''}`} onClick={() => setType('expense')}>
          支出
          <i />
        </button>
        <button type="button" className={`type-tab ${type === 'income' ? 'active income' : ''}`} onClick={() => setType('income')}>
          收入
          <i />
        </button>
        <span className="swipe-hint">← 左右滑动切换 →</span>
      </div>

      <div className="charts-swipe-area" {...swipe}>
        <Card className="chart-card">
          <div className="card-heading">
            <div>
              <h2>分类占比</h2>
              <p>{scope === 'month' ? monthLabel(month) : `${year}年`} · {type === 'expense' ? '支出' : '收入'}</p>
            </div>
            <span className={`count-chip ${type}`}>{recordCount} 笔</span>
          </div>
          <DonutChart
            stats={stats}
            total={total}
            centerLabel={`${scope === 'month' ? '本月' : '全年'}${type === 'expense' ? '支出' : '收入'}`}
            selectedIndex={selectedSlice}
            onSelect={setSelectedSlice}
          />
          <p className="chart-hint">
            {selectedSlice !== null ? '按住圆环左右滑动，连续查看各分类；点击中心取消' : '按住圆环左右滑动，查看分类、金额和占比'}
          </p>
        </Card>

        <Card className="ranking-card">
          <div className="card-heading">
            <div>
              <h2>{type === 'expense' ? '支出排行榜' : '收入排行榜'}</h2>
            </div>
            <span className="muted-label">合计 ¥{formatMoney(total)}</span>
          </div>
          {stats.length === 0 ? (
            <div className="empty-inline">
              <span>{type === 'expense' ? '🍃' : '🌱'}</span>
              <strong>暂无{type === 'expense' ? '支出' : '收入'}数据</strong>
              <small>记录几笔账单后，这里会自动生成分类排行</small>
            </div>
          ) : (
            stats.map((stat, index) => (
              <RankingRow
                key={stat.category.id}
                rank={index + 1}
                stat={stat}
                total={total}
                onClick={() => onOpenCategory(stat.category.id, scope, month)}
              />
            ))
          )}
        </Card>

        <Card className="trend-card">
          <div className="card-heading">
            <div>
              <h2>{year}年收支走势</h2>
              <p>支出 ¥{formatMoney(yearExpenseTotal)} · 收入 ¥{formatMoney(yearIncomeTotal)}</p>
            </div>
            <span className="count-chip">12 个月</span>
          </div>
          <LineChart
            expenseValues={expenseSeries}
            incomeValues={incomeSeries}
            activeMonth={activeTrendMonth}
            onMonthSelect={setActiveTrendMonth}
          />
          <p className="chart-hint">按住折线左右滑动，查看每个月支出与收入金额</p>
        </Card>
      </div>

      <YearPickerModal
        open={yearPickerOpen}
        selected={year}
        onClose={() => setYearPickerOpen(false)}
        onSelect={(value) => onMonthChange(`${value}-${month.slice(5, 7)}`)}
      />
    </div>
  );
}
