import type { Category, RecurringRule, RecordItem, ThemePalette, ThemeKey, TxType } from './types';

export const THEMES: ThemePalette[] = [
  {
    key: 'mint',
    label: '薄荷绿',
    brand: '#0E9F78',
    brandDeep: '#077054',
    brandSoft: '#E4F7F0',
    gradientStart: '#0B8A67',
    gradientEnd: '#3FCB9E',
  },
  {
    key: 'ocean',
    label: '海盐蓝',
    brand: '#2563EB',
    brandDeep: '#1746B4',
    brandSoft: '#E8F0FF',
    gradientStart: '#1F5AE0',
    gradientEnd: '#62A4FA',
  },
  {
    key: 'violet',
    label: '暮光紫',
    brand: '#7C5CFF',
    brandDeep: '#593BD6',
    brandSoft: '#F0ECFF',
    gradientStart: '#6C49FF',
    gradientEnd: '#B590FF',
  },
  {
    key: 'rose',
    label: '樱花粉',
    brand: '#E8558F',
    brandDeep: '#B92E69',
    brandSoft: '#FDECF4',
    gradientStart: '#E0437D',
    gradientEnd: '#FFA1C5',
  },
  {
    key: 'sunset',
    label: '落日橙',
    brand: '#EF762B',
    brandDeep: '#BF5412',
    brandSoft: '#FFF1E5',
    gradientStart: '#ED6A1E',
    gradientEnd: '#F9B93C',
  },
  {
    key: 'graphite',
    label: '石墨黑',
    brand: '#3A4A60',
    brandDeep: '#1F2B3C',
    brandSoft: '#EEF2F7',
    gradientStart: '#263344',
    gradientEnd: '#687C95',
  },
];

export const THEME_MAP: Record<ThemeKey, ThemePalette> = Object.fromEntries(
  THEMES.map((theme) => [theme.key, theme]),
) as Record<ThemeKey, ThemePalette>;

export const DEFAULT_CATEGORIES: Category[] = [
  { id: 'expense-food', name: '餐饮', emoji: '🍜', type: 'expense' },
  { id: 'expense-shopping', name: '购物', emoji: '🛍️', type: 'expense' },
  { id: 'expense-home', name: '住房', emoji: '🏠', type: 'expense' },
  { id: 'expense-transport', name: '交通', emoji: '🚕', type: 'expense' },
  { id: 'expense-telecom', name: '通讯', emoji: '📱', type: 'expense' },
  { id: 'expense-sport', name: '运动', emoji: '🏃', type: 'expense' },
  { id: 'expense-kids', name: '孩子', emoji: '🧸', type: 'expense' },
  { id: 'expense-travel', name: '旅行', emoji: '✈️', type: 'expense' },
  { id: 'expense-other', name: '其他', emoji: '🧾', type: 'expense' },
  { id: 'income-salary', name: '工资', emoji: '💰', type: 'income' },
  { id: 'income-bonus', name: '奖金', emoji: '🎁', type: 'income' },
  { id: 'income-invest', name: '理财', emoji: '📈', type: 'income' },
  { id: 'income-side', name: '副业', emoji: '💼', type: 'income' },
  { id: 'income-other', name: '其他', emoji: '🧾', type: 'income' },
];

export const DEMO_CATEGORIES: Category[] = [
  ...DEFAULT_CATEGORIES,
  { id: 'custom-pet', name: '宠物', emoji: '🐱', type: 'expense', custom: true },
];

export const CATEGORY_EMOJIS = [
  '🍜', '☕', '🍰', '🛒', '🛍️', '👗', '💄', '🏠', '🛋️', '💡',
  '🚕', '🚇', '⛽', '📱', '💻', '🏃', '🏋️', '🧸', '📚', '✈️',
  '🏨', '🎮', '🎬', '🎵', '💊', '🐱', '🎁', '💰', '📈', '💼',
  '🧾', '🌷', '🎂', '🍺', '🚗', '🏖️', '🎨', '🔧',
];

export const CHART_COLORS = [
  '#5B8FF9', '#36C7A0', '#F6BD16', '#E8684A', '#6DC8EC', '#9270CA',
  '#FF9D4D', '#269A99', '#FF99C3', '#9FBB58', '#7C93B5', '#D48F6C',
];

const pad = (value: number) => String(value).padStart(2, '0');

function iso(date: Date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function makeDate(year: number, month: number, day: number) {
  const lastDay = new Date(year, month, 0).getDate();
  return new Date(year, month - 1, Math.min(day, lastDay));
}

function record(
  id: number,
  date: Date,
  type: TxType,
  categoryId: string,
  amount: number,
  note: string,
  today: Date,
): RecordItem {
  const todayIso = iso(today);
  const dateIso = iso(date);
  let createdAt: number;
  if (dateIso === todayIso) {
    // 当天记录在最近 12 小时内错开，避免时间全部相同
    createdAt = Date.now() - ((id * 5_230_000) % 43_200_000);
  } else {
    createdAt = new Date(
      date.getFullYear(),
      date.getMonth(),
      date.getDate(),
      8 + (id * 7) % 13,
      (id * 13) % 60,
    ).getTime();
  }
  return {
    id: `demo-${id}`,
    type,
    amount: Math.round(amount * 100) / 100,
    categoryId,
    note,
    date: dateIso,
    createdAt,
  };
}

export function createDemoState(theme: ThemeKey = 'mint'): {
  records: RecordItem[];
  categories: Category[];
  rules: RecurringRule[];
  theme: ThemeKey;
} {
  const today = new Date();
  const year = today.getFullYear();
  const currentMonth = today.getMonth() + 1;
  const records: RecordItem[] = [];
  let id = 1;

  for (let month = 1; month <= currentMonth; month += 1) {
    const maxDay = month === currentMonth ? today.getDate() : new Date(year, month, 0).getDate();
    const add = (
      day: number,
      type: TxType,
      categoryId: string,
      amount: number,
      note: string,
    ) => {
      if (day > maxDay) return;
      records.push(record(id++, makeDate(year, month, day), type, categoryId, amount, note, today));
    };
    const randomDay = (min: number) => {
      const upper = Math.max(min, maxDay);
      return min + ((id * 17 + month * 11) % Math.max(1, upper - min + 1));
    };

    add(10, 'income', 'income-salary', 15800 + (month * 173) % 1200, '月度工资');
    if (month % 3 === 0) add(15, 'income', 'income-bonus', 1200 + (month * 97) % 1800, '季度奖金');
    if (month % 2 === 0) add(20, 'income', 'income-invest', 120 + (month * 67) % 680, '基金收益');
    add(3, 'income', 'income-side', 600 + (month * 53) % 500, '副业收入');

    add(1, 'expense', 'expense-home', 3600, '房租');
    add(6, 'expense', 'expense-home', 160 + (month * 31) % 180, '水电燃气');
    add(8, 'expense', 'expense-telecom', 59 + (month * 19) % 60, '手机套餐');

    const foodNotes = ['午餐', '晚餐', '咖啡', '周末早午餐', '外卖', '水果零食'];
    for (let i = 0; i < 5; i += 1) {
      add(randomDay(2), 'expense', 'expense-food', 18 + (id * 29) % 92, foodNotes[i % foodNotes.length]);
    }
    const shoppingNotes = ['超市采购', '日用品', '网购', '换季衣物', '家居小物'];
    for (let i = 0; i < 2; i += 1) {
      add(randomDay(3), 'expense', 'expense-shopping', 45 + (id * 41) % 360, shoppingNotes[i % shoppingNotes.length]);
    }
    const transportNotes = ['地铁通勤', '打车', '加油', '共享单车月卡'];
    for (let i = 0; i < 2; i += 1) {
      add(randomDay(2), 'expense', 'expense-transport', 6 + (id * 23) % 120, transportNotes[i % transportNotes.length]);
    }
    add(randomDay(4), 'expense', 'expense-sport', 39 + (id * 17) % 160, '健身房月卡');
    add(randomDay(5), 'expense', 'expense-kids', 69 + (id * 31) % 330, '绘本');
    add(randomDay(4), 'expense', 'custom-pet', 38 + (id * 13) % 120, '猫粮');
    if (month % 3 === 0) {
      add(randomDay(12), 'expense', 'expense-travel', 380 + (id * 71) % 1600, '周末短途旅行');
    }
  }

  return {
    records,
    categories: DEMO_CATEGORIES,
    rules: [
      {
        id: 'rule-rent',
        type: 'expense',
        amount: 3600,
        categoryId: 'expense-home',
        note: '房租',
        frequency: 'monthly',
        monthlyDay: 5,
        weeklyDay: 1,
        startDate: iso(new Date(year, currentMonth - 1, 5)),
        enabled: true,
      },
      {
        id: 'rule-salary',
        type: 'income',
        amount: 16000,
        categoryId: 'income-salary',
        note: '月度工资',
        frequency: 'monthly',
        monthlyDay: 10,
        weeklyDay: 1,
        startDate: iso(new Date(year, currentMonth - 1, 10)),
        enabled: true,
      },
    ],
    theme,
  };
}

export const INITIAL_STATE = createDemoState();
