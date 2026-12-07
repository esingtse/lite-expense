import { useState } from 'react';
import type { Category, RecordItem } from '../types';
import {
  editableAmount,
  evaluateExpression,
  formatExpression,
  formatMoney,
  roundMoney,
  timeOf,
  trimTrailingOperators,
} from '../utils';
import { Keypad } from './Keypad';
import { Icon } from './icons';

export function QuickAmountEditor({
  record,
  category,
  onClose,
  onSave,
  onFullEdit,
}: {
  record: RecordItem;
  category?: Category;
  onClose: () => void;
  onSave: (amount: number) => void;
  onFullEdit: () => void;
}) {
  const [expression, setExpression] = useState(editableAmount(record.amount));
  const [justEvaluated, setJustEvaluated] = useState(true);
  const [error, setError] = useState('');
  const preview = evaluateExpression(trimTrailingOperators(expression));
  const hasOperator = /[+\-*/]/.test(expression);

  const handleKey = (key: string) => {
    if (key === '⌫') {
      setExpression(expression.slice(0, -1));
      setJustEvaluated(false);
      setError('');
      return;
    }
    if (key === 'C') {
      setExpression('');
      setJustEvaluated(false);
      setError('');
      return;
    }
    if (key === '=') {
      const value = evaluateExpression(trimTrailingOperators(expression));
      if (value !== null && value > 0) {
        setExpression(editableAmount(value));
        setJustEvaluated(true);
        setError('');
      } else {
        setError('请输入有效的金额');
      }
      return;
    }
    if (key === '+' || key === '-') {
      if (!expression) return;
      const trimmed = expression.replace(/\.+$/, '');
      setExpression(/[+\-*/×÷]$/.test(trimmed) ? `${trimmed.slice(0, -1)}${key}` : `${trimmed}${key}`);
      setJustEvaluated(false);
      setError('');
      return;
    }
    if (key === '.') {
      if (justEvaluated) {
        setExpression('0.');
        setJustEvaluated(false);
        return;
      }
      const current = expression.split(/[+\-*/]/).pop() || '';
      if (current.includes('.')) return;
      setExpression(`${expression}${current ? '.' : '0.'}`);
      return;
    }
    if (justEvaluated) {
      setExpression(key);
      setJustEvaluated(false);
    } else {
      setExpression(`${expression}${key}`);
    }
    setError('');
  };

  const save = () => {
    const value = evaluateExpression(trimTrailingOperators(expression));
    if (value === null || value <= 0) {
      setError('请输入大于 0 的金额');
      return;
    }
    onSave(roundMoney(value));
    onClose();
  };

  return (
    <div className="modal-backdrop quick-backdrop" onMouseDown={onClose}>
      <div className="bottom-sheet quick-sheet" onMouseDown={(event) => event.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="quick-head">
          <h3>快速修改金额</h3>
          <button type="button" className="circle-btn small" onClick={onClose} aria-label="关闭">
            <Icon name="close" size={17} />
          </button>
        </div>
        <div className="quick-record">
          <div className="record-avatar">{category?.emoji || '🧾'}</div>
          <div>
            <strong>{category?.name || '未分类'}{record.note ? ` · ${record.note}` : ''}</strong>
            <small>
              {Number(record.date.slice(5, 7))}月{Number(record.date.slice(8, 10))}日 · {timeOf(record.createdAt)}
            </small>
          </div>
          <span className={`type-badge ${record.type}`}>{record.type === 'income' ? '收入' : '支出'}</span>
        </div>
        <div className="quick-amount">
          <span className="currency">¥</span>
          <strong>{expression ? formatExpression(expression) : '0'}</strong>
          <small>{hasOperator && preview !== null ? `= ¥${formatMoney(preview)}` : '点击数字直接替换'}</small>
        </div>
        {error && <p className="form-error">{error}</p>}
        <Keypad onKey={handleKey} />
        <button type="button" className="primary-btn quick-save" onClick={save}>
          {preview !== null && preview > 0 ? `保存 · ¥${formatMoney(preview)}` : '保存'}
        </button>
        <button type="button" className="link-btn quick-edit-link" onClick={onFullEdit}>
          <Icon name="edit" size={15} /> 编辑分类、备注或日期
        </button>
      </div>
    </div>
  );
}

export function RecordActionSheet({
  record,
  category,
  onClose,
  onEdit,
  onDelete,
}: {
  record: RecordItem;
  category?: Category;
  onClose: () => void;
  onEdit: () => void;
  onDelete: () => void;
}) {
  return (
    <div className="modal-backdrop sheet-backdrop" onMouseDown={onClose}>
      <div className="bottom-sheet action-sheet" onMouseDown={(event) => event.stopPropagation()}>
        <div className="sheet-handle" />
        <div className="action-record">
          <div className="record-avatar">{category?.emoji || '🧾'}</div>
          <div>
            <strong>{category?.name || '未分类'}{record.note ? ` · ${record.note}` : ''}</strong>
            <small>
              {Number(record.date.slice(5, 7))}月{Number(record.date.slice(8, 10))}日 · {timeOf(record.createdAt)} · {record.type === 'income' ? '收入' : '支出'}
            </small>
          </div>
          <span className={`record-amount ${record.type}`}>
            {record.type === 'income' ? '+' : '-'}¥{formatMoney(record.amount)}
          </span>
        </div>
        <div className="action-divider" />
        <button type="button" className="action-row" onClick={onEdit}>
          <span className="action-icon"><Icon name="edit" size={19} /></span>
          <span><strong>修改这笔账单</strong><small>编辑分类、备注和日期</small></span>
          <Icon name="chevron-right" size={18} className="chevron-muted" />
        </button>
        <button type="button" className="action-row danger" onClick={onDelete}>
          <span className="action-icon"><Icon name="trash" size={19} /></span>
          <span><strong>删除这笔账单</strong><small>删除后不可恢复</small></span>
          <Icon name="chevron-right" size={18} className="chevron-muted" />
        </button>
        <button type="button" className="cancel-btn" onClick={onClose}>取消</button>
      </div>
    </div>
  );
}
