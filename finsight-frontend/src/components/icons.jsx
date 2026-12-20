import {
  Apple, Baby, Banknote, BookOpen, Briefcase, Bus, Car, Carrot, CircleDashed, Clapperboard, Clock, Coffee, Coins,
  Cookie, CreditCard, Droplets, Dumbbell, Fuel, Gem, Gift, GraduationCap, Guitar, HandCoins, HandHeart, HeartPulse,
  House, Landmark, Laptop, Monitor, PawPrint, PiggyBank, Plane, ReceiptText, Scissors, ShieldCheck, Shirt,
  ShoppingBag, ShoppingCart, Smartphone, Sofa, Tag, TreePalm, TrendingUp, Trophy, Users, UtensilsCrossed, Wallet,
  Wifi, Wine, Wrench, Zap,
} from "lucide-react";

// The keys are stored with categories, so they can be added to but not renamed
export const CATEGORY_ICONS = {
  food: UtensilsCrossed, cart: ShoppingCart, bag: ShoppingBag, coffee: Coffee, snack: Cookie, fruit: Apple,
  vegetable: Carrot, drink: Wine, car: Car, bus: Bus, fuel: Fuel, plane: Plane, house: House, sofa: Sofa,
  bill: ReceiptText, power: Zap, water: Droplets, wifi: Wifi, phone: Smartphone, monitor: Monitor, repair: Wrench,
  health: HeartPulse, sport: Dumbbell, shirt: Shirt, beauty: Scissors, film: Clapperboard, book: BookOpen,
  study: GraduationCap, baby: Baby, pet: PawPrint, people: Users, gift: Gift, donate: HandHeart,
  work: Briefcase, trophy: Trophy, growth: TrendingUp, clock: Clock, coins: Coins, savings: PiggyBank, tag: Tag,
};

const BY_NAME = {
  food: "food", groceries: "cart", transport: "bus", entertainment: "film", shopping: "bag", bills: "bill",
  health: "health", medicine: "health", education: "study", salary: "work", rent: "house", travel: "plane", phone: "phone",
  clothing: "shirt", beauty: "beauty", sports: "sport", kids: "baby", gifts: "gift", pets: "pet", car: "car",
  fuel: "fuel", snacks: "snack", electronics: "monitor", repairs: "repair", home: "sofa", donations: "donate",
  social: "people", fruits: "fruit", vegetables: "vegetable", internet: "wifi", electricity: "power", water: "water",
  bonus: "trophy", investments: "growth", "part-time": "clock", "other income": "coins", savings: "savings",
};

export const ACCOUNT_TYPES = {
  CASH: { label: "Cash", icon: Banknote },
  BANK: { label: "Bank account", icon: Landmark },
  SAVINGS: { label: "Savings", icon: PiggyBank },
  INVESTMENT: { label: "Investment", icon: TrendingUp },
  CREDIT_CARD: { label: "Credit card", icon: CreditCard, owed: true },
  LOAN: { label: "Loan", icon: HandCoins, owed: true },
};

// Goals are stored with an emoji; this is the icon each one is drawn as
export const GOAL_ICONS = {
  "🚗": Car, "🏠": House, "✈️": Plane, "💻": Laptop, "📱": Smartphone,
  "🎓": GraduationCap, "💍": Gem, "🛡️": ShieldCheck, "🎸": Guitar, "🏖️": TreePalm,
};

export const iconKey = (name, icon) => (CATEGORY_ICONS[icon] ? icon : BY_NAME[name?.trim().toLowerCase()] ?? "tag");

/** icon is the one the user chose, if any; otherwise the name decides. */
export function CategoryIcon({ name, icon, size = 20 }) {
  const Icon = name ? CATEGORY_ICONS[iconKey(name, icon)] : CircleDashed;
  return <Icon size={size} aria-hidden="true" />;
}

export function Badge({ icon: Icon, children }) {
  return (
    <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-accent-soft text-accent-ink">
      {Icon ? <Icon size={20} aria-hidden="true" /> : children}
    </span>
  );
}

export function CategoryBadge({ name, icon }) {
  return <Badge><CategoryIcon name={name} icon={icon} /></Badge>;
}

export function AccountBadge({ type }) {
  return <Badge icon={ACCOUNT_TYPES[type]?.icon ?? Wallet} />;
}

export function Logo({ size = 36 }) {
  return <img src="/favicon.svg" width={size} height={size} alt="" />;
}
