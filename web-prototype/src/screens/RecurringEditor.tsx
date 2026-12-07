import { useState } from 'react';
import type { AppState, Frequency, RecurringRule, TxType } from '../types';
import {
  editableAmount,
  evaluateExpression,
  formatExpression,
  formatMoney,
  roundMoney,
  todayISO,
  trimTrailingOperators,
  uid,
} from '../utils';
import { Dropdown, Segmented, SwipeTypeTabs } from '../components/ui';
import { Keypad } from '../components/Keypad';
import { Icon } from '../components/icons';

interface RecurringEditorProps {
  state: AppState;
  initial?: RecurringRule;
  onClose: () => void;
  onSave: (rule: RecurringRule) => void;
}

const WEEKDAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

export function RecurringEditor({ state, initial, onClose, onSave }: RecurringEditorProps) {
  const firstCategory = (type: TxType) => state.categories.find((category) => category.type === type);
  const [type, setType] = useState<TxType>(initial?.type || 'expense');
  const [amountText, setAmountText] = useState(initial ? editableAmount(initial.amount) : '');
  const [categoryId, setCategoryId] = useState(initial?.categoryId || firstCategory(initial?.type || 'expense')?.id || '');
  const [note, setNote] = useState(initial?.note || '');
  const [frequency, setFrequency] = useState<Frequency>(initial?.frequency || 'monthly');
  const [monthlyDay, setMonthlyDay] = useState(initial?.monthlyDay || Math.min(new Date().getDate(), 28));
  const [weeklyDay, setWeeklyDay] = useState(initial?.weeklyDay || ((new Date().getDay() + 6) % 7) + 1);
  const [startDate, setStartDate] = useState(initial?.startDate || todayISO());
  const [error, setError] = useState('');
  const [padOpen, setPadOpen] = useState(false);
  const [padExpression, setPadExpression] = useState('');
  const [padFresh, setPadFresh] = useState(true);
  const [padError, setPadError] = useState('');

  const categories = state.categories.filter((category) => category.type === type);
  const selectedCategory = state.categories.find((category) => category.id === categoryId);
  const padPreview = evaluateExpression(trimTrailingOperators(padExpression));

  const openPad = () => {
    setPadExpression(amountText ? editableAmount(Number(amountText)) : '');
    setPadFresh(true);
    setPadError('');
    setPadOpen(true);
  };

  const handlePadKey = (key: string) => {
    if (key === '⌫') {
      setPadExpression(padExpression.slice(0, -1));
      setPadFresh(false);
      setPadError('');
      return;
    }
    if (key === 'C') {
      setPadExpression('');
      setPadFresh(true);
      setPadError('');
      return;
    }
    if (key === '=') {
      const value = evaluateExpression(trimTrailingOperators(padExpression));
      if (value !== null && value > 0) {
        setPadExpression(editableAmount(value));
        setPadFresh(true);
        setPadError('');
      } else {
        setPadError('请输入有效的金额');
      }
      return;
    }
    if (key === '+' || key === '-') {
      if (!padExpression) return;
      const trimmed = padExpression.replace(/\.+$/, '');
      setPadExpression(/[+\-*/×÷]$/.test(trimmed) ? `${trimmed.slice(0, -1)}${key}` : `${trimmed}${key}`);
      setPadFresh(false);
      setPadError('');
      return;
    }
    if (key === '.') {
      if (padFresh) {
        setPadExpression('0.');
        setPadFresh(false);
        setPadError('');
        return;
      }
      const current = padExpression.split(/[+\-*/]/).pop() || '';
      if (current.includes('.')) return;
      setPadExpression(`${padExpression}${current ? '.' : '0.'}`);
      setPadError('');
      return;
    }
    let base = padFresh ? '' : padExpression;
    const current = base.split(/[+\-*/]/).pop() || '';
    if (current.includes('.')) {
      if ((current.split('.')[1] || '').length >= 2) return;
    } else if (current.length >= 8 && key !== '0') {
      return;
    }
    if (current === '0') base = base.slice(0, -1);
    setPadExpression(`${base}${key}`);
    setPadFresh(false);
    setPadError('');
  };

  const applyPad = () => {
    const value = evaluateExpression(trimTrailingOperators(padExpression));
    if (value === null || value <= 0) {
      setPadError('请输入大于 0 的金额');
      return;
    }
    setAmountText(editableAmount(value));
    setPadOpen(false);
    setError('');
  };

  const changeType = (next: TxType) => {
    setType(next);
    if (state.categories.find((category) => category.id === categoryId)?.type !== next) {
      setCategoryId(firstCategory(next)?.id || '');
    }
    setError('');
  };

  const save = () => {
    const amount = Number(amountText);
    if (!Number.isFinite(amount) || amount <= 0) {
      setError('请输入大于 0 的金额');
      return;
    }
    if (!categoryId) {
      setError('请选择一个分类');
      return;
    }
    onSave({
      id: initial?.id || uid('rule'),
      type,
      amount: roundMoney(amount),
      categoryId,
      note: note.trim() || selectedCategory?.name || '定时记账',
      frequency,
      monthlyDay,
      weeklyDay,
      startDate,
      enabled: initial?.enabled ?? true,
    });
    onClose();
  };

  return (
    <div className="full-screen recurring-screen">
      <header className="detail-head">
        <button type="button" className="circle-btn" onClick={onClose} aria-label="返回">
          <Icon name="arrow-left" size={20} />
        </button>
        <div>
          <h1>{initial ? '编辑定时记账' : '新建定时记账'}</h1>
        </div>
      </header>

      <div className="recurring-scroll">
        <div className="intro-card">
          <div className="intro-icon"><Icon name="repeat" size={22} /></div>
          <div>
            <strong>固定账单自动记</strong>
            <p>适合房租、订阅、工资等周期性收支，到期自动补记</p>
          </div>
        </div>

        <p className="small-label">类型</p>
        <SwipeTypeTabs value={type} onChange={changeType} />

        <p className="small-label">金额</p>
        <button type="button" className="amount-field" onClick={openPad}>
          <span className="amount-field-currency">¥</span>
          <strong>{Number(amountText) > 0 ? formatMoney(Number(amountText)) : '0.00'}</strong>
          <span className="amount-field-hint">
            <Icon name="edit" size={14} /> 数字键盘
          </span>
        </button>

        <p className="small-label">分类</p>
        <div className="chip-wrap">
          {categories.map((category) => (
            <button
              key={category.id}
              type="button"
              className={`select-chip ${category.id === categoryId ? 'active' : ''}`}
              onClick={() => {
                setCategoryId(category.id);
                setError('');
              }}
            >
              <span>{category.emoji}</span> {category.name}
            </button>
          ))}
        </div>

        <label className="field-label">
          备注
          <input
            className="text-field"
            placeholder="例如：每月房租"
            value={note}
            maxLength={40}
            onChange={(event) => setNote(event.target.value)}
          />
        </label>

        <p className="small-label">重复频率</p>
        <Segmented<Frequency>
          options={[
            { value: 'daily', label: '每天' },
            { value: 'weekly', label: '每周' },
            { value: 'monthly', label: '每月' },
          ]}
          value={frequency}
          onChange={setFrequency}
        />

        <div className="frequency-detail">
          {frequency === 'monthly' && (
            <>
              <Dropdown
                label="每月几号"
                valueText={`${monthlyDay} 日`}
                options={Array.from({ length: 31 }, (_, index) => index + 1)}
                getLabel={(value) => `${value} 日`}
                selected={monthlyDay}
                onSelect={setMonthlyDay}
              />
              <p className="card-hint">若当月没有 {monthlyDay} 日，将自动记在当月最后一天</p>
            </>
          )}
          {frequency === 'weekly' && (
            <Dropdown
              label="每周几"
              valueText={WEEKDAYS[weeklyDay - 1]}
              options={[1, 2, 3, 4, 5, 6, 7]}
              getLabel={(value) => WEEKDAYS[value - 1]}
              selected={weeklyDay}
              onSelect={setWeeklyDay}
            />
          )}
          {frequency === 'daily' && (
            <div className="daily-hint">每天自动记一笔，适合早餐、通勤等固定小额支出</div>
          )}
        </div>

        <label className="field-label">
          开始日期
          <span className="date-field">
            <span className="date-field-text">{startDate.replace(/-/g, '/')}</span>
            <Icon name="calendar" size={18} className="date-field-icon" />
            <input
              type="date"
              className="date-field-native"
              value={startDate}
              aria-label="选择开始日期"
              onChange={(event) => setStartDate(event.target.value)}
              onClick={(event) => {
                const input = event.currentTarget as HTMLInputElement & { showPicker?: () => void };
                try {
                  input.showPicker?.();
                } catch {
                  // 部分浏览器不允许直接调用时忽略
                }
              }}
            />
          </span>
        </label>
        <p className="card-hint">保存后会补记从开始日期到今天已到期的账目。</p>
        {error && <p className="form-error">{error}</p>}
      </div>

      <div className="recurring-bottom">
        <button type="button" className="primary-btn" onClick={save}>
          {initial ? '保存修改' : '保存定时记账'}
        </button>
      </div>

      {padOpen && (
        <div className="modal-backdrop quick-backdrop" onMouseDown={() => setPadOpen(false)}>
          <div className="bottom-sheet amount-pad-sheet" onMouseDown={(event) => event.stopPropagation()}>
            <div className="sheet-handle" />
            <div className="quick-head">
              <h3>输入金额</h3>
              <button type="button" className="circle-btn small" onClick={() => setPadOpen(false)} aria-label="关闭">
                <Icon name="close" size={17} />
              </button>
            </div>
            <div className="quick-amount">
              <span className="currency">¥</span>
              <strong>{padExpression ? formatExpression(padExpression) : '0'}</strong>
              {padPreview !== null && /[+\-*/]/.test(padExpression) && (
                <small>= ¥{formatMoney(padPreview)}</small>
              )}
            </div>
            {padError && <p className="form-error">{padError}</p>}
            <Keypad onKey={handlePadKey} />
            <button type="button" className="primary-btn amount-pad-confirm" onClick={applyPad}>
              确定
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
