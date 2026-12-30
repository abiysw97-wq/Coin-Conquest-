import {
  ArrowDownLeft,
  ArrowLeftRight,
  Briefcase,
  Car,
  Gift,
  GraduationCap,
  Heart,
  Home,
  LayoutGrid,
  PiggyBank,
  Plane,
  Receipt,
  ShoppingBag,
  ShoppingBasket,
  Star,
  Utensils,
  Wallet,
  Banknote,
} from 'lucide-react';
import type {ExpenseCategoryId, PocketIconId} from '../types/models';

export function CategoryIcon({
  categoryId,
  className = 'w-4 h-4',
}: {
  categoryId: ExpenseCategoryId;
  className?: string;
}) {
  switch (categoryId) {
    case 'FOOD_AND_DRINK':
      return <Utensils className={className} />;
    case 'TRANSPORT':
      return <Car className={className} />;
    case 'SHOPPING':
      return <ShoppingBag className={className} />;
    case 'BILLS_AND_UTILITIES':
      return <Receipt className={className} />;
    case 'TRANSFER':
      return <ArrowLeftRight className={className} />;
    case 'SALARY':
      return <Banknote className={className} />;
    case 'BUSINESS_AND_FREELANCE':
      return <Briefcase className={className} />;
    case 'INCOMING_TRANSFER':
      return <ArrowDownLeft className={className} />;
    case 'BONUS_AND_GIFT':
      return <Gift className={className} />;
    case 'OTHER_INCOME':
      return <PiggyBank className={className} />;
    default:
      return <LayoutGrid className={className} />;
  }
}

export function PocketIcon({
  iconId,
  className = 'w-4 h-4',
}: {
  iconId: PocketIconId;
  className?: string;
}) {
  switch (iconId) {
    case 'work':
      return <Briefcase className={className} />;
    case 'groceries':
      return <ShoppingBasket className={className} />;
    case 'travel':
      return <Plane className={className} />;
    case 'bills':
      return <Receipt className={className} />;
    case 'dining':
      return <Utensils className={className} />;
    case 'home':
      return <Home className={className} />;
    case 'transport':
      return <Car className={className} />;
    case 'health':
      return <Heart className={className} />;
    case 'study':
      return <GraduationCap className={className} />;
    case 'gifts':
      return <Gift className={className} />;
    case 'other':
      return <Star className={className} />;
    default:
      return <Wallet className={className} />;
  }
}

export function CoinConquestLogo({className = 'h-8 w-8 shrink-0'}: {className?: string}) {
  return (
    <svg
      viewBox="0 0 64 64"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={className}
      role="img"
      aria-label="Coin Conquest"
    >
      <defs>
        <linearGradient id="ccShieldBg" x1="8" y1="6" x2="56" y2="58" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#158565" />
          <stop offset="55%" stopColor="#0F6A50" />
          <stop offset="100%" stopColor="#0A4D3A" />
        </linearGradient>
        <linearGradient id="ccCoinFace" x1="20" y1="18" x2="44" y2="46" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FDE68A" />
          <stop offset="55%" stopColor="#E5A93C" />
          <stop offset="100%" stopColor="#B47218" />
        </linearGradient>
        <linearGradient id="ccShieldRim" x1="12" y1="8" x2="52" y2="56" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FDE68A" stopOpacity="0.9" />
          <stop offset="100%" stopColor="#E5A93C" stopOpacity="0.55" />
        </linearGradient>
      </defs>
      {/* Shield Emblem */}
      <path
        d="M32 4.5L53.5 12.2C54.9 12.7 55.8 14 55.8 15.5V30.8C55.8 44.3 45.7 54.4 33.4 59.1C32.5 59.4 31.5 59.4 30.6 59.1C18.3 54.4 8.2 44.3 8.2 30.8V15.5C8.2 14 9.1 12.7 10.5 12.2L32 4.5Z"
        fill="url(#ccShieldBg)"
        stroke="url(#ccShieldRim)"
        strokeWidth="2.5"
        strokeLinejoin="round"
      />
      {/* Inner shield subtle ridge */}
      <path
        d="M32 9.2L50.8 15.9V30.5C50.8 41.4 42.7 49.9 32 54.2C21.3 49.9 13.2 41.4 13.2 30.5V15.9L32 9.2Z"
        stroke="#5AD4AC"
        strokeOpacity="0.28"
        strokeWidth="1.2"
        strokeLinejoin="round"
      />
      {/* Gold Coin */}
      <circle cx="32" cy="31" r="14" fill="url(#ccCoinFace)" stroke="#FDE68A" strokeWidth="1.5" />
      <circle cx="32" cy="31" r="10.2" stroke="#925A10" strokeOpacity="0.45" strokeWidth="1.3" />
      {/* Crown/C Emblem inside coin */}
      <path
        d="M36.2 26.8C35.2 25.6 33.7 25 32 25C28.8 25 26.4 27.6 26.4 31C26.4 34.4 28.8 37 32 37C33.8 37 35.3 36.3 36.3 35.1"
        stroke="#0A4D3A"
        strokeWidth="3"
        strokeLinecap="round"
      />
      <path
        d="M32 22.8V25M32 37V39.2"
        stroke="#0A4D3A"
        strokeWidth="2.2"
        strokeLinecap="round"
      />
    </svg>
  );
}

