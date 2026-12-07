import { useEffect, useMemo, useRef, useState } from 'react';
import type { AppState, RecordItem } from '../types';
import { formatMoney, fuzzyMatch, sortRecords } from '../utils';
import { SwipeRecordRow } from '../components/SwipeRecordRow';
import { Icon } from '../components/icons';

interface SearchProps {
  state: AppState;
  onClose: () => void;
  onEdit: (record: RecordItem) => void;
  onQuickEdit: (record: RecordItem) => void;
  onLongPress: (record: RecordItem) => void;
  onDelete: (record: RecordItem) => void;
}

export function Search({
  state,
  onClose,
  onEdit,
  onQuickEdit,
  onLongPress,
  onDelete,
}: SearchProps) {
  const [query, setQuery] = useState('');
  const inputRef = useRef<HTMLInputElement>(null);
  const categories = useMemo(
    () => new Map(state.categories.map((category) => [category.id, category])),
    [state.categories],
  );

  useEffect(() => {
    window.setTimeout(() => inputRef.current?.focus(), 120);
  }, []);

  const results = useMemo(() => {
    const tokens = query.trim().toLowerCase().split(/\s+/).filter(Boolean);
    if (!tokens.length) return sortRecords(state.records).slice(0, 8);
    return sortRecords(state.records).filter((record) => {
      const category = categories.get(record.categoryId);
      const fields = [
        record.note,
        category?.name || '',
        record.date,
        `${Number(record.date.slice(5, 7))}月${Number(record.date.slice(8, 10))}日`,
        formatMoney(record.amount),
        String(record.amount),
        record.type === 'income' ? '收入' : '支出',
      ];
      return tokens.every((token) => fields.some((field) => fuzzyMatch(field, token)));
    });
  }, [query, state.records, categories]);

  return (
    <div className="full-screen search-screen">
      <div className="search-head">
        <button type="button" className="circle-btn" onClick={onClose} aria-label="返回">
          <Icon name="arrow-left" size={20} />
        </button>
        <div className="search-box">
          <Icon name="search" size={19} className="muted-icon" />
          <input
            ref={inputRef}
            value={query}
            placeholder="搜索备注、分类、金额或日期"
            onChange={(event) => setQuery(event.target.value)}
          />
          {query && (
            <button type="button" className="clear-btn" onClick={() => setQuery('')} aria-label="清空">
              <Icon name="close" size={13} />
            </button>
          )}
        </div>
      </div>

      <div className="search-result-head">
        <span>{query ? '搜索结果' : '最近记录'}</span>
        <small>{query ? `共 ${results.length} 条` : '输入关键词试试'}</small>
      </div>

      <div className="search-results">
        {query && results.length === 0 ? (
          <div className="empty-state compact">
            <div className="empty-emoji">🔍</div>
            <h4>没有找到相关记录</h4>
            <p>换个关键词试试，支持备注、分类、金额和日期的模糊搜索</p>
          </div>
        ) : (
          results.map((record) => (
            <SwipeRecordRow
              key={record.id}
              record={record}
              category={categories.get(record.categoryId)}
              showDate
              onClick={() => onEdit(record)}
              onAmountClick={() => onQuickEdit(record)}
              onLongPress={() => onLongPress(record)}
              onDelete={() => onDelete(record)}
            />
          ))
        )}
      </div>
    </div>
  );
}
