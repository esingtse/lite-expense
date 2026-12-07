import { useMemo, useState } from 'react';
import type { AppState, Category, RecurringRule, ThemeKey, TxType } from '../types';
import { THEMES } from '../data';
import { formatMoney, sortRecords } from '../utils';
import { Card, CategoryEditorModal, ConfirmModal, Segmented } from '../components/ui';
import { CategoryPager } from '../components/CategoryPager';
import { Icon } from '../components/icons';

interface SettingsProps {
  state: AppState;
  onThemeChange: (theme: ThemeKey) => void;
  onAddCategory: (name: string, emoji: string, type: TxType) => void;
  onDeleteCategory: (category: Category) => void;
  onOpenRuleEditor: (rule: RecurringRule | null) => void;
  onToggleRule: (rule: RecurringRule) => void;
  onDeleteRule: (rule: RecurringRule) => void;
  onResetDemo: () => void;
  onClearAll: () => void;
  onMessage: (message: string) => void;
}

const WEEKDAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

function scheduleLabel(rule: RecurringRule) {
  if (rule.frequency === 'daily') return '每天';
  if (rule.frequency === 'weekly') return `每${WEEKDAYS[(rule.weeklyDay || 1) - 1]}`;
  return `每月${rule.monthlyDay || 1}日`;
}

export function Settings({
  state,
  onThemeChange,
  onAddCategory,
  onDeleteCategory,
  onOpenRuleEditor,
  onToggleRule,
  onDeleteRule,
  onResetDemo,
  onClearAll,
  onMessage,
}: SettingsProps) {
  const [categoryType, setCategoryType] = useState<TxType>('expense');
  const [showCategoryEditor, setShowCategoryEditor] = useState(false);
  const [pendingCategory, setPendingCategory] = useState<Category | null>(null);
  const [pendingRule, setPendingRule] = useState<RecurringRule | null>(null);
  const [showResetConfirm, setShowResetConfirm] = useState(false);
  const [showClearConfirm, setShowClearConfirm] = useState(false);

  const categories = useMemo(
    () => state.categories.filter((category) => category.type === categoryType),
    [state.categories, categoryType],
  );
  const categoriesMap = useMemo(
    () => new Map(state.categories.map((category) => [category.id, category])),
    [state.categories],
  );

  const exportCsv = () => {
    const header = '日期,类型,分类,金额,备注';
    const lines = sortRecords(state.records).map((record) => {
      const category = categoriesMap.get(record.categoryId)?.name || '未分类';
      return [record.date, record.type === 'income' ? '收入' : '支出', category, record.amount.toFixed(2), record.note]
        .map((cell) => `"${cell.replace(/"/g, '""')}"`)
        .join(',');
    });
    const blob = new Blob([`\uFEFF${header}\n${lines.join('\n')}`], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = `轻记账_账单_${new Date().toISOString().slice(0, 10)}.csv`;
    anchor.click();
    URL.revokeObjectURL(url);
    onMessage('CSV 已导出');
  };

  return (
    <div className="page settings-page">
      <div className="page-title">
        <h1>我的</h1>
        <p>外观、分类与数据，都在这里</p>
      </div>

      <section className="profile-card">
        <div className="profile-top">
          <div className="profile-logo">¥</div>
          <div>
            <h2>轻记账</h2>
            <p>简单记录，清楚生活</p>
          </div>
          <span className="profile-badge">Web 原型</span>
        </div>
        <div className="profile-stats">
          <div><strong>{state.records.length}</strong><span>累计记账</span></div>
          <div><strong>{state.categories.filter((item) => item.custom).length}</strong><span>自定义分类</span></div>
          <div><strong>{state.rules.length}</strong><span>定时规则</span></div>
        </div>
      </section>

      <Card>
        <div className="section-heading">
          <h2>外观主题</h2>
        </div>
        <div className="theme-grid">
          {THEMES.map((theme) => {
            const active = state.theme === theme.key;
            return (
              <button
                key={theme.key}
                type="button"
                className={`theme-option ${active ? 'active' : ''}`}
                style={active ? { borderColor: theme.brand, background: theme.brandSoft } : undefined}
                onClick={() => onThemeChange(theme.key)}
              >
                <span
                  className="theme-swatch"
                  style={{ background: `linear-gradient(135deg, ${theme.gradientStart}, ${theme.gradientEnd})` }}
                />
                <span>{theme.label}</span>
              </button>
            );
          })}
        </div>
      </Card>

      <Card>
        <div className="section-heading">
          <h2>分类管理</h2>
          <button type="button" className="link-btn" onClick={() => setShowCategoryEditor(true)}>
            添加分类
          </button>
        </div>
        <Segmented<TxType>
          options={[
            { value: 'expense', label: '支出' },
            { value: 'income', label: '收入' },
          ]}
          value={categoryType}
          onChange={(value) => setCategoryType(value)}
        />
        <div className="category-pager-wrap" key={categoryType}>
          <CategoryPager
            categories={categories}
            variant="chip"
            columns={3}
            rows={2}
            onDelete={(category) => setPendingCategory(category)}
          />
        </div>
        <p className="card-hint">删除自定义分类后，原账单会自动归入「其他」</p>
      </Card>

      <Card>
        <div className="section-heading">
          <h2>定时记账</h2>
          <button type="button" className="add-pill" onClick={() => onOpenRuleEditor(null)}>
            <Icon name="plus" size={15} /> 添加
          </button>
        </div>
        <p className="card-hint no-top">房租、订阅、工资等固定收支自动记</p>
        {state.rules.length === 0 ? (
          <div className="rule-empty">
            <span>🕒</span>
            <p>还没有定时记账，添加一条试试</p>
          </div>
        ) : (
          <div className="rule-list">
            {state.rules.map((rule) => {
              const category = categoriesMap.get(rule.categoryId);
              return (
                <div className="rule-row" key={rule.id}>
                  <button type="button" className="rule-main" onClick={() => onOpenRuleEditor(rule)}>
                    <span className="rule-avatar">{category?.emoji || '🧾'}</span>
                    <span className="rule-info">
                      <span className="rule-title">
                        {rule.note || category?.name || '定时记账'}
                        <em className={rule.type}>{rule.type === 'income' ? '+' : '-'}¥{formatMoney(rule.amount)}</em>
                      </span>
                      <small>{scheduleLabel(rule)} · {rule.enabled ? '已开启' : '已暂停'}</small>
                    </span>
                  </button>
                  <button
                    type="button"
                    className={`switch ${rule.enabled ? 'on' : ''}`}
                    aria-label={rule.enabled ? '暂停规则' : '启用规则'}
                    onClick={() => onToggleRule(rule)}
                  >
                    <i />
                  </button>
                  <button
                    type="button"
                    className="icon-plain"
                    onClick={() => setPendingRule(rule)}
                    aria-label="删除规则"
                  >
                    <Icon name="trash" size={17} />
                  </button>
                </div>
              );
            })}
          </div>
        )}
        <p className="card-hint">到期后会在打开 App 或后台检查时自动补记，完全离线。</p>
      </Card>

      <Card>
        <div className="section-heading">
          <h2>数据管理</h2>
        </div>
        <button type="button" className="data-row" onClick={exportCsv}>
          <span className="data-icon"><Icon name="download" size={19} /></span>
          <span><strong>导出 CSV</strong><small>把全部账单保存为表格文件</small></span>
          <Icon name="chevron-right" size={18} className="chevron-muted" />
        </button>
        <button type="button" className="data-row" onClick={() => setShowResetConfirm(true)}>
          <span className="data-icon"><Icon name="sparkles" size={19} /></span>
          <span><strong>重置示例数据</strong><small>恢复一套完整的演示账单</small></span>
          <Icon name="chevron-right" size={18} className="chevron-muted" />
        </button>
        <button type="button" className="data-row danger" onClick={() => setShowClearConfirm(true)}>
          <span className="data-icon"><Icon name="trash" size={19} /></span>
          <span><strong>清空所有账单</strong><small>删除账单和定时规则，保留主题</small></span>
          <Icon name="chevron-right" size={18} className="chevron-muted" />
        </button>
      </Card>

      <Card>
        <div className="section-heading">
          <h2>关于轻记账</h2>
          <span className="muted-label">v1.1.6 · Web 原型</span>
        </div>
        <p className="card-hint no-top">
          这是用于 UI 快速调整的 Web 原型，数据保存在浏览器 localStorage。视觉确认后会同步到 Android App。
        </p>
      </Card>

      <CategoryEditorModal
        open={showCategoryEditor}
        type={categoryType}
        onClose={() => setShowCategoryEditor(false)}
        onSave={(name, emoji) => {
          onAddCategory(name, emoji, categoryType);
          onMessage(`已添加分类「${name}」`);
        }}
      />

      <ConfirmModal
        open={Boolean(pendingCategory)}
        title={`删除分类「${pendingCategory?.name || ''}」？`}
        message="该分类下的账单和定时规则会归入同类别的「其他」中。"
        confirmLabel="删除"
        danger
        onClose={() => setPendingCategory(null)}
        onConfirm={() => {
          if (pendingCategory) onDeleteCategory(pendingCategory);
        }}
      />

      <ConfirmModal
        open={Boolean(pendingRule)}
        title="删除这条定时记账？"
        message="已经生成的历史账单不会被删除。"
        confirmLabel="删除"
        danger
        onClose={() => setPendingRule(null)}
        onConfirm={() => {
          if (pendingRule) onDeleteRule(pendingRule);
        }}
      />

      <ConfirmModal
        open={showResetConfirm}
        title="重置示例数据？"
        message="会覆盖当前账单，恢复一套完整的演示数据，方便调整 UI。"
        confirmLabel="重置"
        onClose={() => setShowResetConfirm(false)}
        onConfirm={() => {
          onResetDemo();
          onMessage('已重置示例数据');
        }}
      />

      <ConfirmModal
        open={showClearConfirm}
        title="清空所有数据？"
        message="账单、定时规则和自定义分类都会删除，操作不可恢复。"
        confirmLabel="确认清空"
        danger
        onClose={() => setShowClearConfirm(false)}
        onConfirm={() => {
          onClearAll();
          onMessage('数据已清空');
        }}
      />
    </div>
  );
}
