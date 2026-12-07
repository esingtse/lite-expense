import { useState } from 'react';
import type { AppState, Category, RecordItem, TxType } from '../types';
import {
  editableAmount,
  evaluateExpression,
  formatExpression,
  formatMoney,
  roundMoney,
  todayISO,
  trimTrailingOperators,
  weekdayLabel,
} from '../utils';
import { Calendar } from '../components/Calendar';
import { CategoryPager } from '../components/CategoryPager';
import { Keypad } from '../components/Keypad';
import { CategoryEditorModal, ConfirmModal, Segmented } from '../components/ui';
import { Icon } from '../components/icons';

interface AddRecordProps {
  state: AppState;
  initial?: RecordItem;
  initialDate?: string;
  onClose: () => void;
  onSave: (record: Omit<RecordItem, 'id' | 'createdAt'>) => void;
  onUpdate: (record: RecordItem) => void;
  onDelete: (record: RecordItem) => void;
  onAddCategory: (name: string, emoji: string, type: TxType) => Category;
  notify: (message: string) => void;
}

export function AddRecord({
  state,
  initial,
  initialDate,
  onClose,
  onSave,
  onUpdate,
  onDelete,
  onAddCategory,
  notify,
}: AddRecordProps) {
  const today = todayISO();
  const firstCategory = (txType: TxType) => state.categories.find((category) => category.type === txType);
  const [type, setType] = useState<TxType>(initial?.type || 'expense');
  const [expression, setExpression] = useState(initial ? editableAmount(initial.amount) : '');
  const [categoryId, setCategoryId] = useState(initial?.categoryId || firstCategory(initial?.type || 'expense')?.id || '');
  const [note, setNote] = useState(initial?.note || '');
  const [date, setDate] = useState(initial?.date || initialDate || today);
  const [showCalendar, setShowCalendar] = useState(false);
  const [showCategoryEditor, setShowCategoryEditor] = useState(false);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [justEvaluated, setJustEvaluated] = useState(false);
  const [error, setError] = useState('');

  const visibleCategories = state.categories.filter((category) => category.type === type);
  const selectedCategory = state.categories.find((category) => category.id === categoryId);
  const preview = evaluateExpression(trimTrailingOperators(expression));
  const hasOperator = /[+\-*/]/.test(expression);
  const markedDates = new Set(state.records.map((record) => record.date));

  const changeType = (next: TxType) => {
    setType(next);
    if (state.categories.find((category) => category.id === categoryId)?.type !== next) {
      setCategoryId(firstCategory(next)?.id || '');
    }
    setError('');
  };

  const appendDigit = (digit: string) => {
    if (justEvaluated) {
      setExpression('');
      setJustEvaluated(false);
    }
    if (expression.length >= 28) return;
    const current = expression.split(/[+\-*/]/).pop() || '';
    if (current.includes('.')) {
      if ((current.split('.')[1] || '').length >= 2) return;
    } else if (current.length >= 8 && digit !== '0') {
      return;
    }
    setExpression(current === '0' ? `${expression.slice(0, -1)}${digit}` : `${expression}${digit}`);
    setError('');
  };

  const appendDot = () => {
    if (justEvaluated) {
      setExpression('');
      setJustEvaluated(false);
    }
    const current = expression.split(/[+\-*/]/).pop() || '';
    if (current.includes('.')) return;
    setExpression(`${expression}${current ? '.' : '0.'}`);
    setError('');
  };

  const appendOperator = (operator: string) => {
    if (!expression) return;
    setJustEvaluated(false);
    const trimmed = expression.replace(/\.+$/, '');
    setExpression(/[+\-*/×÷]$/.test(trimmed) ? `${trimmed.slice(0, -1)}${operator}` : `${trimmed}${operator}`);
    setError('');
  };

  const evaluateNow = () => {
    const value = evaluateExpression(trimTrailingOperators(expression));
    if (value !== null && value > 0) {
      setExpression(editableAmount(value));
      setJustEvaluated(true);
      setError('');
    } else {
      setError('请输入有效的金额');
    }
  };

  const handleKey = (key: string) => {
    if (key === '⌫') {
      setExpression(expression.slice(0, -1));
      setJustEvaluated(false);
      setError('');
    } else if (key === 'C') {
      setExpression('');
      setJustEvaluated(false);
      setError('');
    } else if (key === '=') {
      evaluateNow();
    } else if (key === '+' || key === '-') {
      appendOperator(key);
    } else if (key === '.') {
      appendDot();
    } else {
      appendDigit(key);
    }
  };

  const save = () => {
    const value = evaluateExpression(trimTrailingOperators(expression));
    if (value === null || value <= 0) {
      setError('请输入大于 0 的金额');
      return;
    }
    if (!categoryId) {
      setError('请选择一个分类');
      return;
    }
    if (initial) {
      onUpdate({ ...initial, type, amount: roundMoney(value), categoryId, note: note.trim(), date });
    } else {
      onSave({ type, amount: roundMoney(value), categoryId, note: note.trim(), date });
    }
    onClose();
  };

  const dateText = date === today
    ? `今天 · ${Number(date.slice(5, 7))}月${Number(date.slice(8, 10))}日 ${weekdayLabel(date)}`
    : `${Number(date.slice(5, 7))}月${Number(date.slice(8, 10))}日 ${weekdayLabel(date)}`;

  return (
    <div className="full-screen editor-screen">
      <header className="editor-head">
        <button type="button" className="circle-btn" onClick={onClose} aria-label="关闭">
          <Icon name="close" size={19} />
        </button>
        <h1>{initial ? '编辑账单' : '记一笔'}</h1>
        {initial ? (
          <button type="button" className="circle-btn danger-ghost" onClick={() => setShowDeleteConfirm(true)} aria-label="删除">
            <Icon name="trash" size={19} />
          </button>
        ) : (
          <span className="head-spacer" />
        )}
      </header>

      <div className="editor-scroll">
        <Segmented<TxType>
          className="type-tone"
          options={[
            { value: 'expense', label: '支出' },
            { value: 'income', label: '收入' },
          ]}
          value={type}
          onChange={changeType}
        />

        <div className="amount-head">
          <span>{type === 'expense' ? '支出金额' : '收入金额'}</span>
          {selectedCategory && <span className="selected-category">{selectedCategory.emoji} {selectedCategory.name}</span>}
        </div>
        <div className="amount-display">
          <span className="currency">¥</span>
          <strong>{expression ? formatExpression(expression) : '0'}</strong>
          <i className="caret" />
        </div>
        {hasOperator && preview !== null && (
          <p className="amount-preview">= ¥{formatMoney(preview)}</p>
        )}
        {error && <p className="form-error">{error}</p>}

        <p className="small-label">分类</p>
        <CategoryPager
          categories={visibleCategories}
          selectedId={categoryId}
          onSelect={(id) => {
            setCategoryId(id);
            setError('');
          }}
          onAdd={() => setShowCategoryEditor(true)}
          variant="tile"
          columns={4}
          rows={2}
        />

        <div className="input-row">
          <Icon name="edit" size={19} className="muted-icon" />
          <input
            className="inline-input"
            placeholder="添加备注，例如：和朋友吃火锅"
            value={note}
            maxLength={60}
            onChange={(event) => setNote(event.target.value)}
          />
          {note && <small className="counter">{note.length}/60</small>}
        </div>

        <button
          type="button"
          className="input-row date-row"
          onClick={() => setShowCalendar(!showCalendar)}
        >
          <Icon name="calendar" size={19} className="muted-icon" />
          <span className="date-text">{dateText}</span>
          <span className="date-side">{date === today ? '今天' : date.replace(/-/g, '/')}</span>
          <Icon name={showCalendar ? 'chevron-up' : 'chevron-down'} size={18} className="muted-icon" />
        </button>

        {showCalendar && (
          <Calendar
            selected={date}
            markedDates={markedDates}
            onSelect={(next) => {
              setDate(next);
              setShowCalendar(false);
            }}
          />
        )}
      </div>

      <div className="editor-bottom">
        {!showCalendar && <Keypad onKey={handleKey} />}
        <div className="save-row">
          <button type="button" className="primary-btn save-btn" onClick={save}>
            {preview !== null && preview > 0 ? `保存 · ¥${formatMoney(preview)}` : '保存'}
          </button>
          <button type="button" className="voice-btn" onClick={() => notify('Web 原型暂未接入语音识别，可在真机体验')}>
            <Icon name="mic" size={23} />
          </button>
        </div>
      </div>

      <CategoryEditorModal
        open={showCategoryEditor}
        type={type}
        onClose={() => setShowCategoryEditor(false)}
        onSave={(name, emoji) => {
          const category = onAddCategory(name, emoji, type);
          setCategoryId(category.id);
        }}
      />

      <ConfirmModal
        open={showDeleteConfirm}
        title="删除这笔账单？"
        message="删除后不可恢复。"
        confirmLabel="删除"
        danger
        onClose={() => setShowDeleteConfirm(false)}
        onConfirm={() => {
          if (initial) onDelete(initial);
          onClose();
        }}
      />
    </div>
  );
}
