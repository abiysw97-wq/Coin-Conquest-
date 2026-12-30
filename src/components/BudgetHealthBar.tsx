import type {BudgetHealthStatus} from '../types/models';

export function getBudgetBarColor(status: BudgetHealthStatus, onHero = false): string {
  if (onHero) {
    switch (status) {
      case 'OVER_BUDGET':
        return '#F87171';
      case 'WARNING':
        return '#FBBF24';
      default:
        return '#4ADE80';
    }
  }
  switch (status) {
    case 'OVER_BUDGET':
      return '#DC4C41';
    case 'WARNING':
      return '#D97706';
    default:
      return '#15803D';
  }
}

export function BudgetHealthBar({
  ratio,
  status,
  onHero = false,
  heightClass = 'h-1.5',
}: {
  ratio: number;
  status: BudgetHealthStatus;
  onHero?: boolean;
  heightClass?: string;
}) {
  const clampedPct = Math.min(100, Math.max(0, ratio * 100));
  const barColor = getBudgetBarColor(status, onHero);

  return (
    <div
      className={`w-full overflow-hidden rounded-full ${heightClass} ${
        onHero ? 'bg-white/20' : 'bg-[#E2E7E3] dark:bg-[#28332D]'
      }`}
    >
      <div
        className="h-full rounded-full transition-all duration-300"
        style={{width: `${clampedPct}%`, backgroundColor: barColor}}
      />
    </div>
  );
}
