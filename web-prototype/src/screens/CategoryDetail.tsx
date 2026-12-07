import type { AppState, ChartScope, RecordItem } from '../types';
import {
  dateWithWeekday,
  formatMoney,
  groupByDate,
  monthLabel,
  recordsInMonth,
  recordsInYear,
  sortRecords,
  summarize,
} from '../utils';
import { Card, EmptyState } from '../components/ui';
import { SwipeRecordRow } from '../components/SwipeRecordRow';
import { Icon } from '../components/icons';

interface CategoryDetailProps {
  state: AppState;
  categoryId: string;
  scope: ChartScope;
  month: string;
  onBack: () => void;
  onEdit: (record: RecordItem) => void;
  onQuickEdit: (record: RecordItem) => void;
  onLongPress: (record: RecordItem) => void;
  onDelete: (record: RecordItem) => void;
}

export function CategoryDetail({
  state,
  categoryId,
  scope,
  month,
  onBack,
  onEdit,
  onQuickEdit,
  onLongPress,
  onDelete,
}: CategoryDetailProps) {
  const category = state.categories.find((item) => item.id === categoryId);
  const year = Number(month.slice(0, 4));
  const periodRecords = sortRecords(
    (scope === 'month' ? recordsInMonth(state.records, month) : recordsInYear(state.records, year)).filter(
      (record) => record.categoryId === categoryId,
    ),
  );
  const total = periodRecords.reduce((sum, record) => sum + record.amount, 0);
  const groups = groupByDate(periodRecords);
  const periodText = scope === 'month' ? monthLabel(month) : `${year}年`;

  return (
    <div className="full-screen detail-screen">
      <header className="detail-head">
        <button type="button" className="circle-btn" onClick={onBack} aria-label="返回">
          <Icon name="arrow-left" size={20} />
        </button>
        <div>
          <h1>{category?.name || '分类详情'}</h1>
          <p>{periodText}</p>
        </div>
      </header>
      <div className="detail-body">
        <Card className="detail-summary">
          <div className="detail-avatar">{category?.emoji || '🧾'}</div>
          <div>
            <p>{periodText}{category?.name || ''}</p>
            <strong>¥{formatMoney(total)}</strong>
          </div>
          <span className="count-chip">{periodRecords.length} 笔</span>
        </Card>

        {periodRecords.length === 0 ? (
          <Card>
            <EmptyState
              emoji={category?.emoji || '🧾'}
              title="这段时间没有记录"
              subtitle="换个时间看看，或者去记一笔"
            />
          </Card>
        ) : (
          <>
            <div className="list-heading">
              <h2>全部明细</h2>
            </div>
            {groups.map((group) => {
              const daySummary = summarize(group.records);
              return (
                <Card className="day-card" key={group.date}>
                  <div className="day-header">
                    <span>{dateWithWeekday(group.date)}</span>
                    <span>支出 ¥{formatMoney(daySummary.expense)}</span>
                  </div>
                  {group.records.map((record, index) => (
                    <div key={record.id} className={index > 0 ? 'record-divider' : ''}>
                      <SwipeRecordRow
                        record={record}
                        category={category}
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
          </>
        )}
      </div>
    </div>
  );
}
