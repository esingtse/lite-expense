import { useId, useRef, type PointerEvent as ReactPointerEvent } from 'react';
import type { CategoryStat } from '../types';
import { CHART_COLORS } from '../data';
import { formatMoney, percentText } from '../utils';
import { Icon } from './icons';

function polar(cx: number, cy: number, radius: number, angle: number) {
  const radians = ((angle - 90) * Math.PI) / 180;
  return {
    x: cx + radius * Math.cos(radians),
    y: cy + radius * Math.sin(radians),
  };
}

function donutPath(
  cx: number,
  cy: number,
  outer: number,
  inner: number,
  start: number,
  end: number,
) {
  const large = end - start > 180 ? 1 : 0;
  const p1 = polar(cx, cy, outer, start);
  const p2 = polar(cx, cy, outer, end);
  const p3 = polar(cx, cy, inner, end);
  const p4 = polar(cx, cy, inner, start);
  return [
    `M ${p1.x} ${p1.y}`,
    `A ${outer} ${outer} 0 ${large} 1 ${p2.x} ${p2.y}`,
    `L ${p3.x} ${p3.y}`,
    `A ${inner} ${inner} 0 ${large} 0 ${p4.x} ${p4.y}`,
    'Z',
  ].join(' ');
}

export function DonutChart({
  stats,
  total,
  centerLabel,
  selectedIndex,
  onSelect,
}: {
  stats: CategoryStat[];
  total: number;
  centerLabel: string;
  selectedIndex: number | null;
  onSelect: (index: number | null) => void;
}) {
  const svgRef = useRef<SVGSVGElement>(null);
  const dragging = useRef(false);
  const totalAmount = stats.reduce((sum, item) => sum + item.amount, 0);
  const selected = selectedIndex !== null ? stats[selectedIndex] : undefined;

  const pickAt = (clientX: number, clientY: number) => {
    const svg = svgRef.current;
    if (!svg || totalAmount <= 0) return;
    const rect = svg.getBoundingClientRect();
    const x = ((clientX - rect.left) / rect.width) * 200;
    const y = ((clientY - rect.top) / rect.height) * 200;
    const dx = x - 100;
    const dy = y - 100;
    const distance = Math.hypot(dx, dy);
    if (distance < 60) {
      onSelect(null);
      return;
    }
    if (distance > 118) return;
    let angle = (Math.atan2(dy, dx) * 180) / Math.PI + 90;
    if (angle < 0) angle += 360;
    let cumulative = 0;
    for (let index = 0; index < stats.length; index += 1) {
      const sweep = (stats[index].amount / totalAmount) * 360;
      if (angle >= cumulative && angle < cumulative + sweep) {
        onSelect(index);
        return;
      }
      cumulative += sweep;
    }
  };

  const handleDown = (event: ReactPointerEvent<SVGSVGElement>) => {
    if (event.pointerType === 'mouse' && event.button !== 0) return;
    event.stopPropagation();
    dragging.current = true;
    try {
      event.currentTarget.setPointerCapture(event.pointerId);
    } catch {
      // 指针已释放时忽略
    }
    pickAt(event.clientX, event.clientY);
  };

  const handleMove = (event: ReactPointerEvent<SVGSVGElement>) => {
    if (!dragging.current) return;
    event.stopPropagation();
    pickAt(event.clientX, event.clientY);
  };

  const stopDragging = (event: ReactPointerEvent<SVGSVGElement>) => {
    event.stopPropagation();
    dragging.current = false;
  };

  if (stats.length === 0 || totalAmount <= 0) {
    return (
      <div className="donut-wrap">
        <svg viewBox="0 0 200 200" className="donut-svg">
          <circle cx="100" cy="100" r="80" fill="none" stroke="var(--line)" strokeWidth="28" />
        </svg>
        <div className="donut-center">
          <small>{centerLabel}</small>
          <strong>暂无数据</strong>
        </div>
      </div>
    );
  }

  let angle = 0;
  return (
    <div className="donut-wrap">
      <svg
        ref={svgRef}
        viewBox="0 0 200 200"
        className="donut-svg"
        onPointerDown={handleDown}
        onPointerMove={handleMove}
        onPointerUp={stopDragging}
        onPointerCancel={stopDragging}
      >
        {stats.map((stat, index) => {
          const sweep = (stat.amount / totalAmount) * 360;
          const gap = stats.length > 1 ? Math.min(1.7, sweep * 0.22) : 0;
          const path = donutPath(100, 100, 94, 67, angle + gap / 2, angle + sweep - gap / 2);
          const color = CHART_COLORS[index % CHART_COLORS.length];
          const active = selectedIndex === index;
          const dim = selectedIndex !== null && !active;
          angle += sweep;
          return (
            <path
              key={stat.category.id}
              d={path}
              fill={color}
              opacity={dim ? 0.3 : 1}
              className={`donut-slice ${active ? 'active' : ''}`}
            />
          );
        })}
      </svg>
      <div className="donut-center">
        {selected ? (
          <>
            <small>{selected.category.emoji} {selected.category.name}</small>
            <strong>¥{formatMoney(selected.amount)}</strong>
            <span className="donut-percent" style={{ color: CHART_COLORS[selectedIndex! % CHART_COLORS.length] }}>
              占比 {percentText(selected.amount, totalAmount)}
            </span>
          </>
        ) : (
          <>
            <small>{centerLabel}</small>
            <strong>¥{formatMoney(total)}</strong>
            <span>共 {stats.reduce((sum, item) => sum + item.count, 0)} 笔</span>
          </>
        )}
      </div>
    </div>
  );
}

export function RankingRow({
  rank,
  stat,
  total,
  onClick,
}: {
  rank: number;
  stat: CategoryStat;
  total: number;
  onClick: () => void;
}) {
  const color = CHART_COLORS[(rank - 1) % CHART_COLORS.length];
  const width = total > 0 ? Math.max(2, (stat.amount / total) * 100) : 0;
  return (
    <button type="button" className="ranking-row" onClick={onClick}>
      <span className={`ranking-rank ${rank <= 3 ? 'top' : ''}`} style={rank <= 3 ? { color } : undefined}>
        {rank}
      </span>
      <span className="ranking-avatar" style={{ background: `${color}1f` }}>{stat.category.emoji}</span>
      <span className="ranking-body">
        <span className="ranking-line">
          <span className="ranking-name">{stat.category.name}</span>
          <span className="ranking-amount">¥{formatMoney(stat.amount)}</span>
        </span>
        <span className="ranking-progress-row">
          <span className="ranking-track"><i style={{ width: `${width}%`, background: color }} /></span>
          <span className="ranking-percent">{percentText(stat.amount, total)}</span>
        </span>
      </span>
      <Icon name="chevron-right" size={17} className="chevron-muted" />
    </button>
  );
}

export function LineChart({
  expenseValues,
  incomeValues,
  activeMonth,
  onMonthSelect,
}: {
  expenseValues: number[];
  incomeValues: number[];
  activeMonth: number | null;
  onMonthSelect: (month: number) => void;
}) {
  const gradientId = useId().replace(/:/g, '');
  const dragging = useRef(false);
  const max = Math.max(...expenseValues, ...incomeValues, 0);
  const left = 10;
  const right = 330;
  const top = 18;
  const bottom = 158;
  const step = (right - left) / 11;
  const height = bottom - top;

  const toPoints = (values: number[]) =>
    values.map((value, index) => ({
      x: left + index * step,
      y: bottom - (value / Math.max(1, max)) * height,
      value,
    }));

  const expensePoints = toPoints(expenseValues);
  const incomePoints = toPoints(incomeValues);
  const activeIndex = activeMonth !== null ? activeMonth - 1 : -1;
  const activeExpense = activeIndex >= 0 ? expensePoints[activeIndex] : undefined;
  const activeIncome = activeIndex >= 0 ? incomePoints[activeIndex] : undefined;

  const pathOf = (points: { x: number; y: number }[]) =>
    points.map((point, index) => `${index === 0 ? 'M' : 'L'} ${point.x} ${point.y}`).join(' ');
  const areaOf = (points: { x: number; y: number }[]) =>
    `${pathOf(points)} L ${right} ${bottom} L ${left} ${bottom} Z`;

  const pick = (clientX: number, target: SVGSVGElement) => {
    const rect = target.getBoundingClientRect();
    const x = ((clientX - rect.left) / rect.width) * 340;
    const index = Math.max(0, Math.min(11, Math.round((x - left) / step)));
    onMonthSelect(index + 1);
  };

  const handleDown = (event: ReactPointerEvent<SVGSVGElement>) => {
    if (event.pointerType === 'mouse' && event.button !== 0) return;
    event.stopPropagation();
    dragging.current = true;
    try {
      event.currentTarget.setPointerCapture(event.pointerId);
    } catch {
      // 指针已释放时忽略
    }
    pick(event.clientX, event.currentTarget);
  };

  const handleMove = (event: ReactPointerEvent<SVGSVGElement>) => {
    if (!dragging.current) return;
    event.stopPropagation();
    pick(event.clientX, event.currentTarget);
  };

  const stopDragging = (event: ReactPointerEvent<SVGSVGElement>) => {
    event.stopPropagation();
    dragging.current = false;
  };

  if (max <= 0) {
    return <div className="line-empty">这一年还没有收支记录</div>;
  }

  return (
    <div className="line-chart">
      <div className="line-legend">
        <span className="expense"><i />支出</span>
        <span className="income"><i />收入</span>
        <em>按住左右滑动</em>
      </div>
      <svg
        viewBox="0 0 340 180"
        className="line-svg"
        onPointerDown={handleDown}
        onPointerMove={handleMove}
        onPointerUp={stopDragging}
        onPointerCancel={stopDragging}
      >
        <defs>
          <linearGradient id={`area-expense-${gradientId}`} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="var(--expense)" stopOpacity="0.18" />
            <stop offset="100%" stopColor="var(--expense)" stopOpacity="0.01" />
          </linearGradient>
          <linearGradient id={`area-income-${gradientId}`} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="var(--income)" stopOpacity="0.18" />
            <stop offset="100%" stopColor="var(--income)" stopOpacity="0.01" />
          </linearGradient>
        </defs>
        {[0, 1, 2, 3].map((index) => {
          const y = top + (height / 3) * index;
          return <line key={index} x1={left} y1={y} x2={right} y2={y} stroke="var(--line)" strokeWidth="1" />;
        })}
        {activeExpense && (
          <line
            x1={activeExpense.x}
            y1={top}
            x2={activeExpense.x}
            y2={bottom}
            stroke="var(--brand)"
            strokeOpacity="0.24"
            strokeWidth="1.5"
          />
        )}
        <path d={areaOf(expensePoints)} fill={`url(#area-expense-${gradientId})`} />
        <path d={areaOf(incomePoints)} fill={`url(#area-income-${gradientId})`} />
        <path d={pathOf(expensePoints)} fill="none" stroke="var(--expense)" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
        <path d={pathOf(incomePoints)} fill="none" stroke="var(--income)" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
        {expensePoints.map((point, index) => {
          const active = activeMonth === index + 1;
          if (point.value <= 0 && !active) return null;
          return (
            <g key={`e-${index}`}>
              <circle cx={point.x} cy={point.y} r={active ? 6 : 4} fill="var(--card)" />
              <circle cx={point.x} cy={point.y} r={active ? 4 : 2.6} fill="var(--expense)" />
            </g>
          );
        })}
        {incomePoints.map((point, index) => {
          const active = activeMonth === index + 1;
          if (point.value <= 0 && !active) return null;
          return (
            <g key={`i-${index}`}>
              <circle cx={point.x} cy={point.y} r={active ? 6 : 4} fill="var(--card)" />
              <circle cx={point.x} cy={point.y} r={active ? 4 : 2.6} fill="var(--income)" />
            </g>
          );
        })}
        <text x={left} y={top - 4} fontSize="9" fill="var(--muted)">¥{formatMoney(max)}</text>
      </svg>
      {activeExpense && activeIncome && activeMonth !== null && (
        <div
          className="line-tooltip"
          style={{
            left: `${(activeExpense.x / 340) * 100}%`,
            top: `${(Math.min(activeExpense.y, activeIncome.y) / 180) * 100}%`,
          }}
        >
          <strong>{activeMonth}月</strong>
          <span className="expense-text">支出 ¥{formatMoney(expenseValues[activeIndex] || 0)}</span>
          <span className="income-text">收入 ¥{formatMoney(incomeValues[activeIndex] || 0)}</span>
        </div>
      )}
      <div className="month-axis">
        {Array.from({ length: 12 }, (_, index) => (
          <button
            key={index}
            type="button"
            className={activeMonth === index + 1 ? 'active' : ''}
            onClick={() => onMonthSelect(index + 1)}
          >
            {index + 1}
          </button>
        ))}
      </div>
    </div>
  );
}
