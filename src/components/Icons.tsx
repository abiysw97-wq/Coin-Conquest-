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
