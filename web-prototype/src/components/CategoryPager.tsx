import { useEffect, useRef, useState } from 'react';
import type { Category } from '../types';
import { Icon } from './icons';
import { Dots } from './ui';

interface CategoryPagerProps {
  categories: Category[];
  selectedId?: string;
  onSelect?: (id: string) => void;
  onAdd?: () => void;
  onDelete?: (category: Category) => void;
  variant?: 'tile' | 'chip';
  columns?: number;
  rows?: number;
}

export function CategoryPager({
  categories,
  selectedId,
  onSelect,
  onAdd,
  onDelete,
  variant = 'tile',
  columns = 4,
  rows = 2,
}: CategoryPagerProps) {
  const perPage = columns * rows;
  const tiles: (Category | null)[] = onAdd ? [...categories, null] : [...categories];
  const pages: (Category | null)[][] = [];
  for (let i = 0; i < Math.max(1, Math.ceil(tiles.length / perPage)); i += 1) {
    pages.push(tiles.slice(i * perPage, (i + 1) * perPage));
  }

  const [page, setPage] = useState(0);
  const gesture = useRef<{ x: number; y: number } | null>(null);

  useEffect(() => {
    if (!selectedId) return;
    const index = categories.findIndex((category) => category.id === selectedId);
    if (index >= 0) setPage(Math.floor(index / perPage));
  }, [selectedId, categories, perPage]);

  useEffect(() => {
    if (page > pages.length - 1) setPage(Math.max(0, pages.length - 1));
  }, [page, pages.length]);

  const changePage = (next: number) => {
    setPage(Math.max(0, Math.min(pages.length - 1, next)));
  };

  return (
    <div className={`category-pager ${variant}`}>
      <div
        className="pager-viewport"
        onPointerDown={(event) => {
          gesture.current = { x: event.clientX, y: event.clientY };
        }}
        onPointerUp={(event) => {
          if (!gesture.current) return;
          const dx = event.clientX - gesture.current.x;
          const dy = event.clientY - gesture.current.y;
          gesture.current = null;
          if (Math.abs(dx) < 42 || Math.abs(dx) < Math.abs(dy) * 1.3) return;
          changePage(dx < 0 ? page + 1 : page - 1);
        }}
        onPointerCancel={() => {
          gesture.current = null;
        }}
      >
        <div className="pager-track" style={{ transform: `translateX(-${page * 100}%)` }}>
          {pages.map((items, pageIndex) => (
            <div className="pager-page" key={pageIndex}>
              <div
                className="pager-grid"
                style={{ gridTemplateColumns: `repeat(${columns}, minmax(0, 1fr))` }}
              >
                {Array.from({ length: perPage }, (_, index) => {
                  const item = items[index];
                  if (item === undefined) {
                    return <div key={`empty-${index}`} className="pager-empty" />;
                  }
                  if (item === null) {
                    return (
                      <button
                        key="add"
                        type="button"
                        className="category-tile add-tile"
                        onClick={onAdd}
                      >
                        <span className="tile-avatar add">
                          <Icon name="plus" size={18} />
                        </span>
                        <span>添加</span>
                      </button>
                    );
                  }
                  if (variant === 'chip') {
                    return (
                      <div
                        key={item.id}
                        className={`category-chip ${item.id === selectedId ? 'selected' : ''}`}
                        role="button"
                        tabIndex={0}
                        onClick={() => onSelect?.(item.id)}
                        onKeyDown={(event) => {
                          if (event.key === 'Enter') onSelect?.(item.id);
                        }}
                      >
                        <span className="chip-label">
                          <span>{item.emoji}</span>
                          <span>{item.name}</span>
                        </span>
                        {item.custom && (
                          <button
                            type="button"
                            className="chip-delete"
                            aria-label={`删除分类 ${item.name}`}
                            onClick={(event) => {
                              event.stopPropagation();
                              onDelete?.(item);
                            }}
                          >
                            <Icon name="close" size={11} />
                          </button>
                        )}
                      </div>
                    );
                  }
                  return (
                    <button
                      key={item.id}
                      type="button"
                      className={`category-tile ${item.id === selectedId ? 'selected' : ''}`}
                      onClick={() => onSelect?.(item.id)}
                    >
                      <span className="tile-avatar">{item.emoji}</span>
                      <span>{item.name}</span>
                    </button>
                  );
                })}
              </div>
            </div>
          ))}
        </div>
      </div>
      <Dots count={pages.length} index={page} onSelect={changePage} />
    </div>
  );
}
