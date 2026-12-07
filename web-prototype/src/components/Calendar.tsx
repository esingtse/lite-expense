import { useEffect, useState } from 'react';
import { calendarDays, monthLabel, parseISO, todayISO } from '../utils';
import { Icon } from './icons';

interface CalendarProps {
  selected: string;
  markedDates?: Set<string>;
  onSelect: (date: string) => void;
}

export function Calendar({ selected, markedDates = new Set(), onSelect }: CalendarProps) {
  const [visible, setVisible] = useState(selected.slice(0, 7));
  const today = todayISO();

  useEffect(() => {
    setVisible(selected.slice(0, 7));
  }, [selected]);

  const days = calendarDays(visible);
  const visibleYear = Number(visible.slice(0, 4));
  const visibleMonth = Number(visible.slice(5, 7));

  return (
    <div className="calendar">
      <div className="calendar-head">
        <button
          type="button"
          className="circle-btn small"
          onClick={() => setVisible(`${visibleMonth === 1 ? visibleYear - 1 : visibleYear}-${String(visibleMonth === 1 ? 12 : visibleMonth - 1).padStart(2, '0')}`)}
          aria-label="上个月"
        >
          <Icon name="chevron-left" size={18} />
        </button>
        <strong>{monthLabel(visible)}</strong>
        <button type="button" className="calendar-today" onClick={() => {
          setVisible(today.slice(0, 7));
          onSelect(today);
        }}>
          今天
        </button>
        <button
          type="button"
          className="circle-btn small"
          onClick={() => setVisible(`${visibleMonth === 12 ? visibleYear + 1 : visibleYear}-${String(visibleMonth === 12 ? 1 : visibleMonth + 1).padStart(2, '0')}`)}
          aria-label="下个月"
        >
          <Icon name="chevron-right" size={18} />
        </button>
      </div>
      <div className="calendar-weekdays">
        {['一', '二', '三', '四', '五', '六', '日'].map((day) => (
          <span key={day}>{day}</span>
        ))}
      </div>
      <div className="calendar-grid">
        {days.map((date) => {
          const inMonth = date.slice(0, 7) === visible;
          const active = date === selected;
          const isToday = date === today;
          const marked = markedDates.has(date);
          return (
            <button
              key={date}
              type="button"
              className={`calendar-cell ${active ? 'active' : ''} ${inMonth ? '' : 'outside'} ${isToday ? 'today' : ''}`}
              onClick={() => {
                if (!inMonth) setVisible(date.slice(0, 7));
                onSelect(date);
              }}
            >
              <span>{parseISO(date).getDate()}</span>
              {marked && !active && !isToday && <i className="mark-dot" />}
              {isToday && !active && <i className="today-dot" />}
            </button>
          );
        })}
      </div>
    </div>
  );
}
