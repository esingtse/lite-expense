import type { SVGProps } from 'react';

type IconName =
  | 'search'
  | 'chevron-left'
  | 'chevron-right'
  | 'chevron-down'
  | 'chevron-up'
  | 'plus'
  | 'list'
  | 'pie'
  | 'calendar'
  | 'user'
  | 'close'
  | 'check'
  | 'trash'
  | 'edit'
  | 'mic'
  | 'warning'
  | 'arrow-left'
  | 'repeat'
  | 'download'
  | 'upload'
  | 'sparkles'
  | 'palette'
  | 'info'
  | 'clock';

interface IconProps extends Omit<SVGProps<SVGSVGElement>, 'name'> {
  name: IconName;
  size?: number;
}

export function Icon({ name, size = 20, strokeWidth = 2, ...rest }: IconProps) {
  const common = {
    width: size,
    height: size,
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    strokeWidth,
    strokeLinecap: 'round' as const,
    strokeLinejoin: 'round' as const,
    ...rest,
  };
  switch (name) {
    case 'search':
      return <svg {...common}><circle cx="11" cy="11" r="7" /><path d="m20 20-3.2-3.2" /></svg>;
    case 'chevron-left':
      return <svg {...common}><path d="m15 18-6-6 6-6" /></svg>;
    case 'chevron-right':
      return <svg {...common}><path d="m9 18 6-6-6-6" /></svg>;
    case 'chevron-down':
      return <svg {...common}><path d="m6 9 6 6 6-6" /></svg>;
    case 'chevron-up':
      return <svg {...common}><path d="m6 15 6-6 6 6" /></svg>;
    case 'plus':
      return <svg {...common}><path d="M12 5v14M5 12h14" /></svg>;
    case 'list':
      return <svg {...common}><path d="M8 6h13M8 12h13M8 18h13" /><circle cx="4" cy="6" r="1" fill="currentColor" stroke="none" /><circle cx="4" cy="12" r="1" fill="currentColor" stroke="none" /><circle cx="4" cy="18" r="1" fill="currentColor" stroke="none" /></svg>;
    case 'pie':
      return <svg {...common}><path d="M12 3a9 9 0 1 0 9 9h-9V3Z" /><path d="M15 3.4A9 9 0 0 1 20.6 9H15V3.4Z" fill="currentColor" stroke="none" opacity=".55" /></svg>;
    case 'calendar':
      return <svg {...common}><rect x="3" y="5" width="18" height="16" rx="3" /><path d="M8 3v4M16 3v4M3 10h18" /></svg>;
    case 'user':
      return <svg {...common}><circle cx="12" cy="8" r="4" /><path d="M4 21c.8-4 4-6 8-6s7.2 2 8 6" /></svg>;
    case 'close':
      return <svg {...common}><path d="M6 6l12 12M18 6 6 18" /></svg>;
    case 'check':
      return <svg {...common}><path d="m5 12 4 4L19 6" /></svg>;
    case 'trash':
      return <svg {...common}><path d="M4 7h16M10 11v6M14 11v6M6 7l1 14h10l1-14M9 7V4h6v3" /></svg>;
    case 'edit':
      return <svg {...common}><path d="M4 20h4L20 8l-4-4L4 16v4Z" /><path d="m13 7 4 4" /></svg>;
    case 'mic':
      return <svg {...common}><rect x="9" y="3" width="6" height="12" rx="3" /><path d="M5 11a7 7 0 0 0 14 0M12 18v3M8 21h8" /></svg>;
    case 'warning':
      return <svg {...common}><path d="m12 3 10 18H2L12 3Z" /><path d="M12 9v5" /><circle cx="12" cy="17" r="1" fill="currentColor" stroke="none" /></svg>;
    case 'arrow-left':
      return <svg {...common}><path d="M19 12H5M11 18l-6-6 6-6" /></svg>;
    case 'repeat':
      return <svg {...common}><path d="M17 2l4 4-4 4" /><path d="M3 11V9a3 3 0 0 1 3-3h15M7 22l-4-4 4-4" /><path d="M21 13v2a3 3 0 0 1-3 3H3" /></svg>;
    case 'download':
      return <svg {...common}><path d="M12 3v12M7 10l5 5 5-5M5 21h14" /></svg>;
    case 'upload':
      return <svg {...common}><path d="M12 16V4M7 9l5-5 5 5M5 21h14" /></svg>;
    case 'sparkles':
      return <svg {...common}><path d="m12 3 1.8 4.2L18 9l-4.2 1.8L12 15l-1.8-4.2L6 9l4.2-1.8L12 3ZM19 15l.9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9L19 15Z" /></svg>;
    case 'palette':
      return <svg {...common}><path d="M12 3a9 9 0 1 0 0 18h1.5a2.5 2.5 0 0 0 0-5H12a2 2 0 0 1 0-4h3a6 6 0 0 0 0-12h-3Z" /><circle cx="7.5" cy="9" r="1" fill="currentColor" stroke="none" /><circle cx="9.5" cy="5.5" r="1" fill="currentColor" stroke="none" /><circle cx="14" cy="5" r="1" fill="currentColor" stroke="none" /></svg>;
    case 'info':
      return <svg {...common}><circle cx="12" cy="12" r="9" /><path d="M12 11v5" /><circle cx="12" cy="8" r="1" fill="currentColor" stroke="none" /></svg>;
    case 'clock':
      return <svg {...common}><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></svg>;
    default:
      return null;
  }
}
