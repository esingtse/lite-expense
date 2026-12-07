import { useCallback, useEffect, useRef, useState, type CSSProperties } from 'react';
import type {
  AppState,
  Category,
  ChartScope,
  RecurringRule,
  RecordItem,
  ThemeKey,
  TxType,
} from './types';
import { createDemoState, DEFAULT_CATEGORIES, THEME_MAP } from './data';
import { currentMonth, roundMoney, uid } from './utils';
import { Home } from './screens/Home';
import { Charts } from './screens/Charts';
import { Monthly } from './screens/Monthly';
import { Settings } from './screens/Settings';
import { AddRecord } from './screens/AddRecord';
import { Search } from './screens/Search';
import { CategoryDetail } from './screens/CategoryDetail';
import { RecurringEditor } from './screens/RecurringEditor';
import { MonthPickerModal, ConfirmModal } from './components/ui';
import { QuickAmountEditor, RecordActionSheet } from './components/Overlays';
import { Icon } from './components/icons';

type Tab = 'home' | 'charts' | 'monthly' | 'settings';
const STORAGE_KEY = 'jizhang-proto-v1';

function loadState(): AppState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return createDemoState();
    const parsed = JSON.parse(raw) as AppState;
    if (!Array.isArray(parsed.records) || !Array.isArray(parsed.categories)) return createDemoState();
    if (!parsed.categories.length) parsed.categories = DEFAULT_CATEGORIES;
    return parsed;
  } catch {
    return createDemoState();
  }
}

function App() {
  const [state, setState] = useState<AppState>(loadState);
  const [tab, setTab] = useState<Tab>('home');
  const [month, setMonth] = useState(currentMonth());
  const [monthlyReturn, setMonthlyReturn] = useState<{ month: string; scrollY: number } | null>(null);
  const [searchOpen, setSearchOpen] = useState(false);
  const [monthPickerOpen, setMonthPickerOpen] = useState(false);
  const [editor, setEditor] = useState<{ record?: RecordItem; date?: string } | null>(null);
  const [quickEdit, setQuickEdit] = useState<RecordItem | null>(null);
  const [actionRecord, setActionRecord] = useState<RecordItem | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<RecordItem | null>(null);
  const [categoryDetail, setCategoryDetail] = useState<{
    categoryId: string;
    scope: ChartScope;
    month: string;
  } | null>(null);
  const [recurringEditor, setRecurringEditor] = useState<{ rule?: RecurringRule } | null>(null);
  const [toast, setToast] = useState<string | null>(null);
  const toastTimer = useRef<number | null>(null);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  }, [state]);

  useEffect(() => {
    const meta = document.querySelector('meta[name="theme-color"]');
    if (!meta) return undefined;
    const update = () => {
      const overlayOpen = Boolean(
        searchOpen || editor || quickEdit || actionRecord || categoryDetail || recurringEditor,
      );
      const header = document.querySelector('.home-header');
      const headerVisible = tab === 'home' && header ? header.getBoundingClientRect().bottom > 8 : false;
      const useBrand = !overlayOpen && headerVisible;
      meta.setAttribute('content', useBrand ? THEME_MAP[state.theme].gradientStart : '#F3F5F7');
    };
    update();
    window.addEventListener('scroll', update, { passive: true });
    window.addEventListener('resize', update);
    return () => {
      window.removeEventListener('scroll', update);
      window.removeEventListener('resize', update);
    };
  }, [state.theme, tab, searchOpen, editor, quickEdit, actionRecord, categoryDetail, recurringEditor]);

  const notify = (message: string) => {
    setToast(message);
    if (toastTimer.current !== null) window.clearTimeout(toastTimer.current);
    toastTimer.current = window.setTimeout(() => setToast(null), 2200);
  };

  const addRecord = (input: Omit<RecordItem, 'id' | 'createdAt'>) => {
    const record: RecordItem = {
      ...input,
      id: uid(),
      amount: roundMoney(input.amount),
      createdAt: Date.now(),
    };
    setState((previous) => ({ ...previous, records: [...previous.records, record] }));
    notify('已记一笔');
  };

  const updateRecord = (record: RecordItem) => {
    setState((previous) => ({
      ...previous,
      records: previous.records.map((item) => (item.id === record.id ? record : item)),
    }));
    notify('已保存修改');
  };

  const deleteRecord = (record: RecordItem) => {
    setState((previous) => ({
      ...previous,
      records: previous.records.filter((item) => item.id !== record.id),
    }));
    notify('已删除这笔记录');
  };

  const addCategory = (name: string, emoji: string, type: TxType): Category => {
    const category: Category = {
      id: uid('category'),
      name,
      emoji,
      type,
      custom: true,
    };
    setState((previous) => ({ ...previous, categories: [...previous.categories, category] }));
    notify(`已添加分类「${name}」`);
    return category;
  };

  const deleteCategory = (category: Category) => {
    const fallback = state.categories.find(
      (item) => item.type === category.type && item.id !== category.id && !item.custom,
    );
    if (!fallback) return;
    setState((previous) => ({
      ...previous,
      categories: previous.categories.filter((item) => item.id !== category.id),
      records: previous.records.map((record) =>
        record.categoryId === category.id ? { ...record, categoryId: fallback.id } : record,
      ),
      rules: previous.rules.map((rule) =>
        rule.categoryId === category.id ? { ...rule, categoryId: fallback.id } : rule,
      ),
    }));
    notify(`已删除分类，账单归入「${fallback.name}」`);
  };

  const saveRule = (rule: RecurringRule) => {
    setState((previous) => ({
      ...previous,
      rules: previous.rules.some((item) => item.id === rule.id)
        ? previous.rules.map((item) => (item.id === rule.id ? rule : item))
        : [...previous.rules, rule],
    }));
    notify('定时记账已保存');
  };

  const toggleRule = (rule: RecurringRule) => {
    setState((previous) => ({
      ...previous,
      rules: previous.rules.map((item) =>
        item.id === rule.id ? { ...item, enabled: !item.enabled } : item,
      ),
    }));
    notify(rule.enabled ? '已暂停定时记账' : '已开启定时记账');
  };

  const deleteRule = (rule: RecurringRule) => {
    setState((previous) => ({
      ...previous,
      rules: previous.rules.filter((item) => item.id !== rule.id),
    }));
    notify('已删除定时记账');
  };

  const resetDemo = () => {
    setState(createDemoState(state.theme));
  };

  const clearAll = () => {
    setState((previous) => ({
      ...previous,
      records: [],
      rules: [],
      categories: DEFAULT_CATEGORIES,
    }));
  };

  const theme = THEME_MAP[state.theme];
  const themeStyle = {
    '--brand': theme.brand,
    '--brand-deep': theme.brandDeep,
    '--brand-soft': theme.brandSoft,
    '--grad-start': theme.gradientStart,
    '--grad-end': theme.gradientEnd,
  } as CSSProperties;

  const openAdd = (date?: string) => setEditor({ date });
  const openEdit = (record: RecordItem) => setEditor({ record });
  const openQuickEdit = (record: RecordItem) => setQuickEdit(record);
  const openAction = (record: RecordItem) => setActionRecord(record);

  const returnToMonthly = useCallback(() => {
    if (!monthlyReturn) return;
    const { month: targetMonth, scrollY } = monthlyReturn;
    setMonth(targetMonth);
    setTab('monthly');
    setMonthlyReturn(null);
    window.setTimeout(() => window.scrollTo({ top: scrollY }), 40);
  }, [monthlyReturn]);

  useEffect(() => {
    const blocked = Boolean(
      !monthlyReturn ||
        tab !== 'home' ||
        searchOpen ||
        monthPickerOpen ||
        editor ||
        quickEdit ||
        actionRecord ||
        categoryDetail ||
        recurringEditor,
    );
    if (blocked) return;
    let start: { x: number; y: number; side: 'left' | 'right' } | null = null;
    const handleDown = (event: PointerEvent) => {
      if (event.pointerType === 'mouse' && event.button !== 0) return;
      if (event.clientX <= 26) start = { x: event.clientX, y: event.clientY, side: 'left' };
      else if (event.clientX >= window.innerWidth - 26) {
        start = { x: event.clientX, y: event.clientY, side: 'right' };
      }
    };
    const handleUp = (event: PointerEvent) => {
      if (!start) return;
      const dx = event.clientX - start.x;
      const dy = event.clientY - start.y;
      const horizontal = Math.abs(dx) > 60 && Math.abs(dx) > Math.abs(dy) * 1.2;
      const matched = horizontal && (start.side === 'left' ? dx > 0 : dx < 0);
      start = null;
      if (matched) returnToMonthly();
    };
    const reset = () => {
      start = null;
    };
    document.addEventListener('pointerdown', handleDown, true);
    document.addEventListener('pointerup', handleUp, true);
    document.addEventListener('pointercancel', reset, true);
    return () => {
      document.removeEventListener('pointerdown', handleDown, true);
      document.removeEventListener('pointerup', handleUp, true);
      document.removeEventListener('pointercancel', reset, true);
    };
  }, [
    monthlyReturn,
    tab,
    searchOpen,
    monthPickerOpen,
    editor,
    quickEdit,
    actionRecord,
    categoryDetail,
    recurringEditor,
    returnToMonthly,
  ]);

  const navigateTab = (next: Tab) => {
    setMonthlyReturn(null);
    setTab(next);
    setSearchOpen(false);
    setCategoryDetail(null);
  };

  return (
    <div className="app-viewport" style={themeStyle}>
      <div className="app-shell">
        {tab === 'home' && (
          <Home
            state={state}
            month={month}
            onMonthChange={setMonth}
            onOpenMonthPicker={() => setMonthPickerOpen(true)}
            onSearch={() => setSearchOpen(true)}
            onAdd={() => openAdd()}
            onEdit={openEdit}
            onQuickEdit={openQuickEdit}
            onLongPress={openAction}
            onDelete={deleteRecord}
            fromMonthly={Boolean(monthlyReturn)}
            onBackToMonthly={returnToMonthly}
          />
        )}
        {tab === 'charts' && (
          <Charts
            state={state}
            month={month}
            onMonthChange={setMonth}
            onOpenMonthPicker={() => setMonthPickerOpen(true)}
            onOpenCategory={(categoryId, scope, selectedMonth) => {
              setCategoryDetail({ categoryId, scope, month: selectedMonth });
            }}
          />
        )}
        {tab === 'monthly' && (
          <Monthly
            state={state}
            month={month}
            onMonthChange={setMonth}
            onSelectMonth={(next) => {
              setMonthlyReturn({ month, scrollY: window.scrollY });
              setMonth(next);
              setTab('home');
              window.scrollTo({ top: 0 });
            }}
          />
        )}
        {tab === 'settings' && (
          <Settings
            state={state}
            onThemeChange={(next: ThemeKey) => setState((previous) => ({ ...previous, theme: next }))}
            onAddCategory={(name, emoji, type) => {
              addCategory(name, emoji, type);
            }}
            onDeleteCategory={deleteCategory}
            onOpenRuleEditor={(rule) => setRecurringEditor({ rule: rule || undefined })}
            onToggleRule={toggleRule}
            onDeleteRule={deleteRule}
            onResetDemo={resetDemo}
            onClearAll={clearAll}
            onMessage={notify}
          />
        )}

        <nav className="bottom-nav">
          <NavItem icon="list" label="明细" active={tab === 'home'} onClick={() => navigateTab('home')} />
          <NavItem icon="pie" label="图表" active={tab === 'charts'} onClick={() => navigateTab('charts')} />
          <button type="button" className="nav-add" onClick={() => openAdd()} aria-label="快速记账">
            <Icon name="plus" size={27} />
          </button>
          <NavItem icon="calendar" label="月账单" active={tab === 'monthly'} onClick={() => navigateTab('monthly')} />
          <NavItem icon="user" label="我的" active={tab === 'settings'} onClick={() => navigateTab('settings')} />
        </nav>

        <MonthPickerModal
          open={monthPickerOpen}
          selected={month}
          onClose={() => setMonthPickerOpen(false)}
          onSelect={setMonth}
        />

        {searchOpen && (
          <Search
            state={state}
            onClose={() => setSearchOpen(false)}
            onEdit={openEdit}
            onQuickEdit={openQuickEdit}
            onLongPress={openAction}
            onDelete={deleteRecord}
          />
        )}

        {categoryDetail && (
          <CategoryDetail
            state={state}
            categoryId={categoryDetail.categoryId}
            scope={categoryDetail.scope}
            month={categoryDetail.month}
            onBack={() => setCategoryDetail(null)}
            onEdit={openEdit}
            onQuickEdit={openQuickEdit}
            onLongPress={openAction}
            onDelete={deleteRecord}
          />
        )}

        {editor && (
          <AddRecord
            state={state}
            initial={editor.record}
            initialDate={editor.date}
            onClose={() => setEditor(null)}
            onSave={addRecord}
            onUpdate={updateRecord}
            onDelete={deleteRecord}
            onAddCategory={addCategory}
            notify={notify}
          />
        )}

        {recurringEditor && (
          <RecurringEditor
            state={state}
            initial={recurringEditor.rule}
            onClose={() => setRecurringEditor(null)}
            onSave={saveRule}
          />
        )}

        {quickEdit && (
          <QuickAmountEditor
            record={quickEdit}
            category={state.categories.find((category) => category.id === quickEdit.categoryId)}
            onClose={() => setQuickEdit(null)}
            onSave={(amount) => {
              updateRecord({ ...quickEdit, amount });
            }}
            onFullEdit={() => {
              const record = quickEdit;
              setQuickEdit(null);
              setEditor({ record });
            }}
          />
        )}

        {actionRecord && (
          <RecordActionSheet
            record={actionRecord}
            category={state.categories.find((category) => category.id === actionRecord.categoryId)}
            onClose={() => setActionRecord(null)}
            onEdit={() => {
              const record = actionRecord;
              setActionRecord(null);
              setEditor({ record });
            }}
            onDelete={() => {
              setDeleteTarget(actionRecord);
              setActionRecord(null);
            }}
          />
        )}

        <ConfirmModal
          open={Boolean(deleteTarget)}
          title="删除这笔账单？"
          message="删除后不可恢复。"
          confirmLabel="删除"
          danger
          onClose={() => setDeleteTarget(null)}
          onConfirm={() => {
            if (deleteTarget) deleteRecord(deleteTarget);
          }}
        />

        {toast && <div className="toast">{toast}</div>}
      </div>
    </div>
  );
}

function NavItem({
  icon,
  label,
  active,
  onClick,
}: {
  icon: 'list' | 'pie' | 'calendar' | 'user';
  label: string;
  active: boolean;
  onClick: () => void;
}) {
  return (
    <button type="button" className={`nav-item ${active ? 'active' : ''}`} onClick={onClick}>
      <span className="nav-icon"><Icon name={icon} size={21} /></span>
      <span>{label}</span>
    </button>
  );
}

export default App;
