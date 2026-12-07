import type { AppState, RecordItem } from '../types';
import {
  currentMonth,
  dateWithWeekday,
  formatMoney,
  groupByDate,
  monthLabel,
  recordsInMonth,
  summarize,
} from '../utils';
import { Card, EmptyState } from '../components/ui';
import { SwipeRecordRow } from '../components/SwipeRecordRow';
import { Icon } from '../components/icons';

interface HomeProps {
  state: AppState;
  month: string;
  onMonthChange: (month: string) => void;
  onOpenMonthPicker: () => void;
  onSearch: () => void;
  onAdd: () => void;
  onEdit: (record: RecordItem) => void;
  onQuickEdit: (record: RecordItem) => void;
  onLongPress: (record: RecordItem) => void;
  onDelete: (record: RecordItem) => void;
  fromMonthly?: boolean;
  onBackToMonthly?: () => void;
}

export function Home({
  state,
  month,
  onMonthChange,
  onOpenMonthPicker,
  onSearch,
  onAdd,
  onEdit,
  onQuickEdit,
  onLongPress,
  onDelete,
  fromMonthly = false,
  onBackToMonthly,
}: HomeProps) {
  const monthRecords = recordsInMonth(state.records, month);
  const summary = summarize(monthRecords);
  const groups = groupByDate(monthRecords);
  const categories = new Map(state.categories.map((category) => [category.id, category]));
  const thisMonth = currentMonth();

  return (
    <div className="page home-page">
      <header className="home-header">
        <div className="home-top">
          {fromMonthly && (
            <button type="button" className="home-back" onClick={onBackToMonthly} aria-label="返回月账单">
              <Icon name="arrow-left" size={20} />
            </button>
          )}
          <div>
            <h1>轻记账</h1>
            <p>把每一笔都记清楚</p>
          </div>
          <button type="button" className="header-icon-btn" onClick={onSearch} aria-label="搜索">
            <Icon name="search" size={21} />
          </button>
        </div>
        <div className="month-row">
          <button type="button" className="month-label" onClick={onOpenMonthPicker}>
            {monthLabel(month)}
            <Icon name="chevron-down" size={16} />
          </button>
          <span className="month-row-spacer" />
          {month === thisMonth ? (
            <span className="header-count">{monthRecords.length} 笔</span>
          ) : (
            <button type="button" className="header-pill" onClick={() => onMonthChange(thisMonth)}>
              回到本月
            </button>
          )}
        </div>
        <p className="expense-label">本月支出</p>
        <div className="hero-amount">
          <span>¥</span>
          <strong>{formatMoney(summary.expense)}</strong>
        </div>
        <div className="header-stats">
          <div className="glass-stat">
            <small>本月收入</small>
            <strong>¥{formatMoney(summary.income)}</strong>
          </div>
          <div className="glass-stat">
            <small>本月结余</small>
            <strong>{summary.balance < 0 ? '-¥' : '¥'}{formatMoney(summary.balance)}</strong>
          </div>
        </div>
      </header>

      <div className="page-body">
        {monthRecords.length === 0 ? (
          <Card className="empty-card">
            <EmptyState
              emoji="🧾"
              title="这个月还没有账单"
              subtitle="点击底部的 + 号，记录第一笔收支"
              actionLabel="记第一笔"
              onAction={onAdd}
            />
          </Card>
        ) : (
          <>
            <div className="list-heading">
              <h2>本月账单</h2>
              <span>共 {monthRecords.length} 笔</span>
            </div>
            {groups.map((group) => {
              const daySummary = summarize(group.records);
              return (
                <Card className="day-card" key={group.date}>
                  <div className="day-header">
                    <span>{dateWithWeekday(group.date)}</span>
                    <span>
                      {daySummary.expense > 0 && `支出 ¥${formatMoney(daySummary.expense)}`}
                      {daySummary.expense > 0 && daySummary.income > 0 && '  ·  '}
                      {daySummary.income > 0 && `收入 ¥${formatMoney(daySummary.income)}`}
                    </span>
                  </div>
                  {group.records.map((record, index) => (
                    <div key={record.id} className={index > 0 ? 'record-divider' : ''}>
                      <SwipeRecordRow
                        record={record}
                        category={categories.get(record.categoryId)}
                        onClick={() => onEdit(record)}
                        onAmountClick={() => onQuickEdit(record)}
                        onLongPress={() => onLongPress(record)}
                        onDelete={() => onDelete(record)}
                      />
                    </div>
                  ))}
                </Card>
              );
            })}
            <p className="list-footer">本月共 {monthRecords.length} 笔记录</p>
          </>
        )}
      </div>
    </div>
  );
}
