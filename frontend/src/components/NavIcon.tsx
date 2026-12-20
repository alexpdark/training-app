export type AppTab = 'home' | 'programs' | 'diary' | 'profile' | 'admin';

export default function NavIcon({ tab }: { tab: AppTab }) {
  const shared = { width: 21, height: 21, viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', strokeWidth: 1.7, strokeLinecap: 'round' as const, strokeLinejoin: 'round' as const };
  if (tab === 'home') return <svg {...shared}><path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z" /></svg>;
  if (tab === 'programs') return <svg {...shared}><path d="M4 5h16M4 12h16M4 19h16" /><path d="M8 3v4m8 3v4m-5 3v4" /></svg>;
  if (tab === 'diary') return <svg {...shared}><rect x="4" y="4" width="16" height="17" rx="2" /><path d="M8 2v4m8-4v4M8 11h8m-8 4h5" /></svg>;
  if (tab === 'admin') return <svg {...shared}><path d="M12 3 4 7v5c0 5 3.5 8 8 9 4.5-1 8-4 8-9V7z" /><path d="m9 12 2 2 4-4" /></svg>;
  return <svg {...shared}><circle cx="12" cy="8" r="4" /><path d="M5 21v-2a7 7 0 0 1 14 0v2" /></svg>;
}