export type TxType = 'expense' | 'income';
export type ThemeKey = 'mint' | 'ocean' | 'violet' | 'rose' | 'sunset' | 'graphite';
export type ChartScope = 'month' | 'year';
export type Frequency = 'daily' | 'weekly' | 'monthly';

export interface Category {
  id: string;
  name: string;
  emoji: string;
  type: TxType;
  custom?: boolean;
}

export interface RecordItem {
  id: string;
  type: TxType;
  amount: number;
  categoryId: string;
  note: string;
  date: string;
  createdAt: number;
}

export interface RecurringRule {
  id: string;
  type: TxType;
  amount: number;
  categoryId: string;
  note: string;
  frequency: Frequency;
  monthlyDay?: number;
  weeklyDay?: number;
  startDate: string;
  enabled: boolean;
}

export interface AppState {
  records: RecordItem[];
  categories: Category[];
  rules: RecurringRule[];
  theme: ThemeKey;
}

export interface Summary {
  expense: number;
  income: number;
  balance: number;
}

export interface CategoryStat {
  category: Category;
  amount: number;
  count: number;
}

export interface ThemePalette {
  key: ThemeKey;
  label: string;
  brand: string;
  brandDeep: string;
  brandSoft: string;
  gradientStart: string;
  gradientEnd: string;
}
