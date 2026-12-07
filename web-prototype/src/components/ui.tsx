import {
  useEffect,
  useRef,
  useState,
  type CSSProperties,
  type PointerEvent as ReactPointerEvent,
  type ReactNode,
} from 'react';
import type { Category, ThemePalette, TxType } from '../types';
import { CATEGORY_EMOJIS, THEMES } from '../data';
import { addMonths, monthLabel } from '../utils';
import { Icon } from './icons';

export function Card({
  children,
  className = '',
  style,
}: {
  children: ReactNode;
  className?: string;
  style?: CSSProperties;
}) {
  return (
    <section className={`card ${className}`} style={style}>
      {children}
    </section>
  );
}

export function Segmented<T extends string>({
  options,
  value,
  onChange,
  className = '',
}: {
  options: { value: T; label: string }[];
  value: T;
  onChange: (value: T) => void;
  className?: string;
}) {
  return (
    <div className={`segmented ${className}`}>
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          className={`segment segment-${option.value} ${option.value === value ? 'active' : ''}`}
          onClick={() => onChange(option.value)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}

export function Dots({
  count,
  index,
  onSelect,
}: {
  count: number;
  index: number;
  onSelect?: (index: number) => void;
}) {
  if (count <= 1) return null;
  return (
    <div className="dots">
      {Array.from({ length: count }, (_, i) => (
        <button
          key={i}
          type="button"
          aria-label={`第 ${i + 1} 页`}
          className={`dot ${i === index ? 'active' : ''}`}
          onClick={() => onSelect?.(i)}
        />
      ))}
    </div>
  );
}

export function Modal({
  open,
  onClose,
  children,
  className = '',
}: {
  open: boolean;
  onClose: () => void;
  children: ReactNode;
  className?: string;
}) {
  if (!open) return null;
  return (
    <div className="modal-backdrop" onMouseDown={onClose}>
      <div className={`modal-card ${className}`} onMouseDown={(event) => event.stopPropagation()}>
        {children}
      </div>
    </div>
  );
}

export function BottomSheet({
  open,
  onClose,
  children,
  className = '',
}: {
  open: boolean;
  onClose: () => void;
  children: ReactNode;
  className?: string;
}) {
  if (!open) return null;
  return (
    <div className="modal-backdrop sheet-backdrop" onMouseDown={onClose}>
      <div
        className={`bottom-sheet ${className}`}
        onMouseDown={(event) => event.stopPropagation()}
      >
        <div className="sheet-handle" />
        {children}
      </div>
    </div>
  );
}

export function FullScreen({
  open,
  children,
  className = '',
}: {
  open: boolean;
  children: ReactNode;
  className?: string;
}) {
  if (!open) return null;
  return <div className={`full-screen ${className}`}>{children}</div>;
}

export function ConfirmModal({
  open,
  title,
  message,
  confirmLabel = '确定',
  danger = false,
  onClose,
  onConfirm,
}: {
  open: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  danger?: boolean;
  onClose: () => void;
  onConfirm: () => void;
}) {
  return (
    <Modal open={open} onClose={onClose}>
      <h3 className="modal-title">{title}</h3>
      <p className="modal-message">{message}</p>
      <div className="modal-actions">
        <button type="button" className="text-btn muted" onClick={onClose}>
          取消
        </button>
        <button
          type="button"
          className={`text-btn ${danger ? 'danger' : 'brand'}`}
          onClick={() => {
            onConfirm();
            onClose();
          }}
        >
          {confirmLabel}
        </button>
      </div>
    </Modal>
  );
}

export function MonthPickerModal({
  open,
  selected,
  onClose,
  onSelect,
}: {
  open: boolean;
  selected: string;
  onClose: () => void;
  onSelect: (month: string) => void;
}) {
  const selectedYear = Number(selected.slice(0, 4));
  const [year, setYear] = useState(selectedYear);
  const current = new Date();
  const currentMonth = `${current.getFullYear()}-${String(current.getMonth() + 1).padStart(2, '0')}`;

  useEffect(() => {
    if (open) setYear(selectedYear);
  }, [open, selectedYear]);

  return (
    <Modal open={open} onClose={onClose} className="month-picker-modal">
      <div className="modal-heading">
        <h3 className="modal-title">选择月份</h3>
        <button type="button" className="circle-btn small" onClick={onClose} aria-label="关闭">
          <Icon name="close" size={17} />
        </button>
      </div>
      <div className="year-switcher">
        <button type="button" className="circle-btn" onClick={() => setYear(year - 1)} aria-label="上一年">
          <Icon name="chevron-left" />
        </button>
        <strong>{year}年</strong>
        <button type="button" className="circle-btn" onClick={() => setYear(year + 1)} aria-label="下一年">
          <Icon name="chevron-right" />
        </button>
      </div>
      <div className="month-grid">
        {Array.from({ length: 12 }, (_, index) => {
          const value = index + 1;
          const key = `${year}-${String(value).padStart(2, '0')}`;
          const active = key === selected;
          const isCurrent = key === currentMonth;
          return (
            <button
              key={key}
              type="button"
              className={`month-cell ${active ? 'active' : ''} ${isCurrent ? 'current' : ''}`}
              onClick={() => {
                onSelect(key);
                onClose();
              }}
            >
              {value}月
            </button>
          );
        })}
      </div>
      {selected !== currentMonth && (
        <button
          type="button"
          className="back-current"
          onClick={() => {
            onSelect(currentMonth);
            onClose();
          }}
        >
          回到本月 · {monthLabel(currentMonth)}
        </button>
      )}
    </Modal>
  );
}

export function YearPickerModal({
  open,
  selected,
  onClose,
  onSelect,
}: {
  open: boolean;
  selected: number;
  onClose: () => void;
  onSelect: (year: number) => void;
}) {
  const currentYear = new Date().getFullYear();
  const years = Array.from({ length: currentYear + 2 - 2000 }, (_, index) => currentYear + 1 - index);
  const selectedRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!open) return undefined;
    const timer = window.setTimeout(() => {
      selectedRef.current?.scrollIntoView({ block: 'center' });
    }, 30);
    return () => window.clearTimeout(timer);
  }, [open, selected]);

  return (
    <Modal open={open} onClose={onClose} className="month-picker-modal">
      <div className="modal-heading">
        <h3 className="modal-title">选择年份</h3>
        <button type="button" className="circle-btn small" onClick={onClose} aria-label="关闭">
          <Icon name="close" size={17} />
        </button>
      </div>
      <div className="year-grid">
        {years.map((year) => (
          <button
            key={year}
            ref={year === selected ? selectedRef : undefined}
            type="button"
            className={`month-cell ${year === selected ? 'active' : ''} ${year === currentYear ? 'current' : ''}`}
            onClick={() => {
              onSelect(year);
              onClose();
            }}
          >
            {year}年
          </button>
        ))}
      </div>
      {selected !== currentYear && (
        <button
          type="button"
          className="back-current"
          onClick={() => {
            onSelect(currentYear);
            onClose();
          }}
        >
          回到今年 · {currentYear}年
        </button>
      )}
    </Modal>
  );
}

export function EmptyState({
  emoji,
  title,
  subtitle,
  actionLabel,
  onAction,
}: {
  emoji: string;
  title: string;
  subtitle: string;
  actionLabel?: string;
  onAction?: () => void;
}) {
  return (
    <div className="empty-state">
      <div className="empty-emoji">{emoji}</div>
      <h4>{title}</h4>
      <p>{subtitle}</p>
      {actionLabel && onAction && (
        <button type="button" className="primary-btn small" onClick={onAction}>
          <Icon name="plus" size={16} /> {actionLabel}
        </button>
      )}
    </div>
  );
}

export function CategoryEditorModal({
  open,
  type,
  onClose,
  onSave,
}: {
  open: boolean;
  type: TxType;
  onClose: () => void;
  onSave: (name: string, emoji: string) => void;
}) {
  const [name, setName] = useState('');
  const [emoji, setEmoji] = useState('🍜');

  useEffect(() => {
    if (open) {
      setName('');
      setEmoji('🍜');
    }
  }, [open]);

  return (
    <Modal open={open} onClose={onClose}>
      <h3 className="modal-title">添加{type === 'expense' ? '支出' : '收入'}分类</h3>
      <label className="field-label">
        分类名称
        <input
          className="text-field"
          value={name}
          maxLength={8}
          placeholder="例如：宠物、咖啡"
          onChange={(event) => setName(event.target.value)}
        />
      </label>
      <p className="small-label">选择图标</p>
      <div className="emoji-grid">
        {CATEGORY_EMOJIS.map((item) => (
          <button
            key={item}
            type="button"
            className={`emoji-cell ${item === emoji ? 'active' : ''}`}
            onClick={() => setEmoji(item)}
          >
            {item}
          </button>
        ))}
      </div>
      <div className="modal-actions">
        <button type="button" className="text-btn muted" onClick={onClose}>
          取消
        </button>
        <button
          type="button"
          className="text-btn brand"
          disabled={!name.trim()}
          onClick={() => {
            onSave(name.trim(), emoji);
            onClose();
          }}
        >
          添加
        </button>
      </div>
    </Modal>
  );
}

export function Dropdown<T>({
  label,
  valueText,
  options,
  getLabel,
  selected,
  onSelect,
}: {
  label: string;
  valueText: string;
  options: T[];
  getLabel: (value: T) => string;
  selected: T;
  onSelect: (value: T) => void;
}) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return undefined;
    const handle = (event: MouseEvent) => {
      if (ref.current && !ref.current.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', handle);
    return () => document.removeEventListener('mousedown', handle);
  }, [open]);

  return (
    <div className="dropdown" ref={ref}>
      <button type="button" className="dropdown-field" onClick={() => setOpen(!open)}>
        <span>
          <small>{label}</small>
          <strong>{valueText}</strong>
        </span>
        <Icon name="chevron-down" size={18} className={`dropdown-arrow ${open ? 'open' : ''}`} />
      </button>
      {open && (
        <div className="dropdown-menu">
          {options.map((option) => {
            const active = option === selected;
            return (
              <button
                key={String(option)}
                type="button"
                className={`dropdown-item ${active ? 'active' : ''}`}
                onClick={() => {
                  onSelect(option);
                  setOpen(false);
                }}
              >
                <span>{getLabel(option)}</span>
                {active && <Icon name="check" size={17} />}
              </button>
            );
          })}
        </div>
      )}
    </div>
  );
}

export function useSwipe(onLeft: () => void, onRight: () => void) {
  const gesture = useRef<{ x: number; y: number; captured: boolean } | null>(null);
  return {
    onPointerDown: (event: ReactPointerEvent) => {
      if (event.pointerType === 'mouse' && event.button !== 0) return;
      gesture.current = { x: event.clientX, y: event.clientY, captured: false };
    },
    onPointerMove: (event: ReactPointerEvent) => {
      const current = gesture.current;
      if (!current || current.captured) return;
      const dx = event.clientX - current.x;
      const dy = event.clientY - current.y;
      if (Math.abs(dx) > 12 && Math.abs(dx) > Math.abs(dy) * 1.1) {
        current.captured = true;
        try {
          (event.currentTarget as HTMLElement).setPointerCapture(event.pointerId);
        } catch {
          // 指针已释放时忽略
        }
      }
    },
    onPointerUp: (event: ReactPointerEvent) => {
      const current = gesture.current;
      gesture.current = null;
      if (!current) return;
      const dx = event.clientX - current.x;
      const dy = event.clientY - current.y;
      if (Math.abs(dx) < 42 || Math.abs(dx) < Math.abs(dy) * 1.1) return;
      if (dx < 0) onLeft();
      else onRight();
    },
    onPointerCancel: () => {
      gesture.current = null;
    },
  };
}

export function SwipeTypeTabs({
  value,
  onChange,
}: {
  value: TxType;
  onChange: (value: TxType) => void;
}) {
  const swipe = useSwipe(() => onChange('income'), () => onChange('expense'));
  return (
    <div className="swipe-type" {...swipe}>
      <div className="swipe-type-row">
        <button
          type="button"
          className={`swipe-type-option ${value === 'expense' ? 'active expense' : ''}`}
          onClick={() => onChange('expense')}
        >
          支出
        </button>
        <button
          type="button"
          className={`swipe-type-option ${value === 'income' ? 'active income' : ''}`}
          onClick={() => onChange('income')}
        >
          收入
        </button>
      </div>
      <p>← 左右滑动切换 →</p>
    </div>
  );
}

export function ThemeDots({ theme }: { theme: ThemePalette }) {
  return (
    <span
      className="theme-dot"
      style={{
        background: `linear-gradient(135deg, ${theme.gradientStart}, ${theme.gradientEnd})`,
      }}
    />
  );
}

export { THEMES };
export type { Category };
