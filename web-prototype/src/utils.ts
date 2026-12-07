import type { Category, CategoryStat, RecordItem, Summary, TxType } from './types';

const pad = (value: number) => String(value).padStart(2, '0');

export function todayISO() {
  return toISO(new Date());
}

export function toISO(date: Date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function parseISO(value: string) {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, (month || 1) - 1, day || 1);
}

export function currentMonth() {
  return todayISO().slice(0, 7);
}

export function monthLabel(month: string) {
  const [year, value] = month.split('-');
  return `${year}年${Number(value)}月`;
}

export function yearMonthFrom(month: string) {
  const [year, value] = month.split('-').map(Number);
  return { year, month: value };
}

export function addMonths(month: string, delta: number) {
  const { year, month: value } = yearMonthFrom(month);
  const date = new Date(year, value - 1 + delta, 1);
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}`;
}

export function addYears(month: string, delta: number) {
  const { year, month: value } = yearMonthFrom(month);
  return `${year + delta}-${pad(value)}`;
}

export function daysInMonth(year: number, month: number) {
  return new Date(year, month, 0).getDate();
}

export function daysInMonthOf(month: string) {
  const { year, month: value } = yearMonthFrom(month);
  return daysInMonth(year, value);
}

export function weekdayLabel(date: string) {
  const value = parseISO(date).getDay();
  return `周${['日', '一', '二', '三', '四', '五', '六'][value]}`;
}

export function dateLabel(date: string) {
  const today = todayISO();
  if (date === today) return '今天';
  const yesterday = new Date();
  yesterday.setDate(yesterday.getDate() - 1);
  if (date === toISO(yesterday)) return '昨天';
  const parsed = parseISO(date);
  return `${parsed.getMonth() + 1}月${parsed.getDate()}日`;
}

export function dateWithWeekday(date: string) {
  return `${dateLabel(date)} ${weekdayLabel(date)}`;
}

export function fullDate(date: string) {
  const parsed = parseISO(date);
  return `${parsed.getFullYear()}年${parsed.getMonth() + 1}月${parsed.getDate()}日 ${weekdayLabel(date)}`;
}

export function monthTitleFromDate(date: string) {
  return date.slice(0, 7);
}

export function formatMoney(value: number) {
  return Math.abs(value).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

export function timeOf(timestamp: number) {
  return new Date(timestamp).toLocaleTimeString('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function roundMoney(value: number) {
  return Math.round((value + Number.EPSILON) * 100) / 100;
}

export function editableAmount(value: number) {
  const rounded = roundMoney(value);
  return rounded % 1 === 0 ? String(Math.trunc(rounded)) : String(rounded);
}

export function summarize(records: RecordItem[]): Summary {
  let expense = 0;
  let income = 0;
  records.forEach((item) => {
    if (item.type === 'expense') expense += item.amount;
    else income += item.amount;
  });
  return {
    expense: roundMoney(expense),
    income: roundMoney(income),
    balance: roundMoney(income - expense),
  };
}

export function recordsInMonth(records: RecordItem[], month: string) {
  return records.filter((item) => item.date.startsWith(month));
}

export function recordsInYear(records: RecordItem[], year: number) {
  return records.filter((item) => parseISO(item.date).getFullYear() === year);
}

export function sortRecords(records: RecordItem[]) {
  return [...records].sort((a, b) => {
    if (a.date !== b.date) return a.date < b.date ? 1 : -1;
    return b.createdAt - a.createdAt;
  });
}

export function groupByDate(records: RecordItem[]) {
  const groups: { date: string; records: RecordItem[] }[] = [];
  sortRecords(records).forEach((item) => {
    const last = groups[groups.length - 1];
    if (last && last.date === item.date) last.records.push(item);
    else groups.push({ date: item.date, records: [item] });
  });
  return groups;
}

export function categoryStats(
  records: RecordItem[],
  categories: Category[],
  type: TxType,
): CategoryStat[] {
  const map = new Map(categories.map((category) => [category.id, category]));
  const grouped = new Map<string, { amount: number; count: number }>();
  records.forEach((item) => {
    if (item.type !== type) return;
    const current = grouped.get(item.categoryId) || { amount: 0, count: 0 };
    current.amount += item.amount;
    current.count += 1;
    grouped.set(item.categoryId, current);
  });
  return Array.from(grouped.entries())
    .map(([categoryId, value]) => {
      const category = map.get(categoryId);
      if (!category) return null;
      return { category, amount: roundMoney(value.amount), count: value.count };
    })
    .filter((value): value is CategoryStat => Boolean(value))
    .filter((value) => value.amount > 0)
    .sort((a, b) => b.amount - a.amount);
}

export function monthlySeries(records: RecordItem[], year: number, type: TxType) {
  const values = Array.from({ length: 12 }, () => 0);
  records.forEach((item) => {
    if (item.type !== type) return;
    const parsed = parseISO(item.date);
    if (parsed.getFullYear() === year) values[parsed.getMonth()] += item.amount;
  });
  return values.map(roundMoney);
}

export function percent(value: number, total: number) {
  if (total <= 0) return 0;
  return (value / total) * 100;
}

export function percentText(value: number, total: number) {
  return `${percent(value, total).toFixed(1)}%`;
}

export function uid(prefix = 'r') {
  return `${prefix}-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 7)}`;
}

export function fuzzyMatch(text: string, query: string) {
  const source = text.toLowerCase();
  const target = query.trim().toLowerCase();
  if (!target) return true;
  if (source.includes(target)) return true;
  let index = 0;
  for (const char of source) {
    if (char === target[index]) index += 1;
    if (index === target.length) return true;
  }
  return false;
}

export function evaluateExpression(expression: string): number | null {
  const text = trimTrailingOperators(expression).replace(/\s/g, '');
  if (!text) return null;
  let index = 0;
  const peek = () => (index < text.length ? text[index] : null);

  const parseFactor = (): number => {
    const char = peek();
    if (char === '+') {
      index += 1;
      return parseFactor();
    }
    if (char === '-') {
      index += 1;
      return -parseFactor();
    }
    if (char === '(') {
      index += 1;
      const value = parseExpression();
      if (peek() !== ')') throw new Error('括号不匹配');
      index += 1;
      return value;
    }
    const start = index;
    let dots = 0;
    while (peek() !== null && (peek()!.match(/\d/) || peek() === '.')) {
      if (peek() === '.') dots += 1;
      if (dots > 1) throw new Error('数字格式错误');
      index += 1;
    }
    if (start === index) throw new Error('无法识别');
    return Number(text.slice(start, index));
  };

  const parseTerm = (): number => {
    let value = parseFactor();
    while (peek() === '*' || peek() === '/') {
      const operator = peek();
      index += 1;
      const next = parseFactor();
      value = operator === '*' ? value * next : value / next;
    }
    return value;
  };

  const parseExpression = (): number => {
    let value = parseTerm();
    while (peek() === '+' || peek() === '-') {
      const operator = peek();
      index += 1;
      const next = parseTerm();
      value = operator === '+' ? value + next : value - next;
    }
    return value;
  };

  try {
    const value = parseExpression();
    if (index !== text.length || !Number.isFinite(value)) return null;
    return value;
  } catch {
    return null;
  }
}

export function trimTrailingOperators(expression: string) {
  return expression.replace(/[+\-*/×÷.]+$/, '');
}

export function formatExpression(expression: string) {
  return expression.replace(/\*/g, '×').replace(/\//g, '÷');
}

export function calendarDays(month: string) {
  const { year, month: value } = yearMonthFrom(month);
  const first = new Date(year, value - 1, 1);
  const offset = (first.getDay() + 6) % 7;
  const start = new Date(year, value - 1, 1 - offset);
  return Array.from({ length: 42 }, (_, index) => {
    const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + index);
    return toISO(date);
  });
}
