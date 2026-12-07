import { useEffect, useRef, useState, type MouseEvent as ReactMouseEvent } from 'react';
import type { Category, RecordItem } from '../types';
import { formatMoney } from '../utils';
import { Icon } from './icons';

interface SwipeRecordRowProps {
  record: RecordItem;
  category?: Category;
  onClick: () => void;
  onAmountClick: () => void;
  onLongPress: () => void;
  onDelete: () => void;
  showDate?: boolean;
}

export function SwipeRecordRow({
  record,
  category,
  onClick,
  onAmountClick,
  onLongPress,
  onDelete,
  showDate = false,
}: SwipeRecordRowProps) {
  const [offset, setOffset] = useState(0);
  const [open, setOpen] = useState(false);
  const [armed, setArmed] = useState(false);
  const [dragging, setDragging] = useState(false);
  const start = useRef<{ x: number; y: number; base: number } | null>(null);
  const moved = useRef(false);
  const longPressed = useRef(false);
  const suppressClick = useRef(false);
  const timer = useRef<number | null>(null);
  const rowRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return undefined;
    const handleOutside = (event: PointerEvent) => {
      const target = event.target as Node | null;
      if (rowRef.current && target && !rowRef.current.contains(target)) {
        setOpen(false);
        setArmed(false);
        setOffset(0);
      }
    };
    document.addEventListener('pointerdown', handleOutside, true);
    return () => document.removeEventListener('pointerdown', handleOutside, true);
  }, [open]);

  const clearTimer = () => {
    if (timer.current !== null) {
      window.clearTimeout(timer.current);
      timer.current = null;
    }
  };

  const close = () => {
    setOpen(false);
    setArmed(false);
    setOffset(0);
  };

  const time = new Date(record.createdAt).toLocaleTimeString('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
  });
  const subtitle = [record.note, showDate ? `${Number(record.date.slice(5, 7))}月${Number(record.date.slice(8, 10))}日` : '', time]
    .filter(Boolean)
    .join(' · ');

  const contentClick = () => {
    if (suppressClick.current) {
      suppressClick.current = false;
      return;
    }
    if (open) {
      close();
      return;
    }
    onClick();
  };

  const amountClick = (event: ReactMouseEvent) => {
    event.stopPropagation();
    if (suppressClick.current) {
      suppressClick.current = false;
      return;
    }
    if (open) {
      close();
      return;
    }
    onAmountClick();
  };

  return (
    <div className="swipe-row" ref={rowRef}>
      <div className="swipe-action">
        <button
          type="button"
          className={`swipe-delete ${armed ? 'armed' : ''}`}
          onClick={() => {
            if (armed) {
              setArmed(false);
              setOpen(false);
              setOffset(0);
              onDelete();
            } else {
              setArmed(true);
            }
          }}
        >
          <Icon name={armed ? 'warning' : 'trash'} size={19} />
          <span>{armed ? '确认删除' : '删除'}</span>
          {armed && <small>再次点击</small>}
        </button>
      </div>
      <div
        className={`swipe-content ${dragging ? 'dragging' : ''}`}
        style={{ transform: `translateX(${offset}px)` }}
        onPointerDown={(event) => {
          if (event.button !== 0) return;
          start.current = { x: event.clientX, y: event.clientY, base: open ? -84 : 0 };
          moved.current = false;
          longPressed.current = false;
          clearTimer();
          timer.current = window.setTimeout(() => {
            if (!moved.current) {
              longPressed.current = true;
              suppressClick.current = true;
              onLongPress();
            }
          }, 520);
        }}
        onPointerMove={(event) => {
          if (!start.current) return;
          const dx = event.clientX - start.current.x;
          const dy = event.clientY - start.current.y;
          if (Math.abs(dx) > 6 || Math.abs(dy) > 6) {
            clearTimer();
            moved.current = true;
          }
          if (Math.abs(dx) > Math.abs(dy) * 1.2 && Math.abs(dx) > 6) {
            if (!dragging) {
              try {
                (event.currentTarget as HTMLElement).setPointerCapture(event.pointerId);
              } catch {
                // 合成事件或指针已释放时忽略
              }
            }
            setDragging(true);
            setOffset(Math.max(-84, Math.min(0, start.current.base + dx)));
          }
        }}
        onPointerUp={() => {
          clearTimer();
          if (start.current && moved.current) {
            const target = offset < -42 ? -84 : 0;
            setOpen(target === -84);
            setOffset(target);
            if (target === 0) setArmed(false);
            suppressClick.current = true;
            window.setTimeout(() => {
              suppressClick.current = false;
            }, 50);
          }
          setDragging(false);
          start.current = null;
        }}
        onPointerCancel={() => {
          clearTimer();
          setDragging(false);
          setOffset(open ? -84 : 0);
          start.current = null;
        }}
        onClick={contentClick}
      >
        <div className="record-row">
          <div className="record-avatar">{category?.emoji || '🧾'}</div>
          <div className="record-main">
            <div className="record-title">{category?.name || '未分类'}</div>
            <div className="record-subtitle">{subtitle}</div>
          </div>
          <button
            type="button"
            className={`record-amount ${record.type === 'income' ? 'income' : 'expense'}`}
            onClick={amountClick}
          >
            {record.type === 'income' ? '+' : '-'}¥{formatMoney(record.amount)}
          </button>
        </div>
      </div>
    </div>
  );
}
