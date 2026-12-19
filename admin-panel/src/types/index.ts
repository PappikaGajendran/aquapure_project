import { Timestamp } from 'firebase/firestore';

export const PRODUCT_CATEGORIES = [
  'Water Purifiers',
  'Water Dispensers',
  'Water Pumps',
  'Water Filters',
  'RO Membranes',
  'Filter Cartridges',
  'Spare Parts',
  'Accessories',
] as const;

export type ProductCategory = (typeof PRODUCT_CATEGORIES)[number];

export const IMAGE_KEYS = [
  'ic_prod_ro_wall',
  'ic_prod_ro_undersink',
  'ic_prod_dispenser_floor',
  'ic_prod_dispenser_tabletop',
  'ic_prod_pump_booster',
  'ic_prod_pump_submersible',
  'ic_prod_filter_sediment',
  'ic_prod_filter_carbon',
  'ic_prod_membrane_ro',
  'ic_prod_membrane_uf',
  'ic_prod_cartridge_mineral',
  'ic_prod_cartridge_uv',
  'ic_prod_spare_valve',
  'ic_prod_spare_smps',
  'ic_prod_acc_tds_meter',
  'ic_prod_acc_faucet',
] as const;

export interface Product {
  id: string;
  name: string;
  sku: string;
  description: string;
  category: ProductCategory;
  customerPrice: number;
  stockQuantity: number;
  rating: number;
  reviewCount: number;
  available: boolean;
  imageKey: string;
  imageUrl?: string;
  stages: string;
  capacity: string;
  warrantyMonths: number;
  featured: boolean;
  bestSeller: boolean;
  recentlyAdded: boolean;
  recommended: boolean;
  createdAt?: Timestamp;
  updatedAt?: Timestamp;
}

export interface DealerProduct {
  id: string;
  productId: string;
  sku: string;
  wholesalePrice: number;
  minBulkQty: number;
  bulkTierQty: number;
  bulkTierDiscountPercent: number;
  updatedAt?: Timestamp;
}

export interface OrderLineItem {
  productId: string;
  name: string;
  sku: string;
  qty: number;
  unitPrice: number;
}

export type OrderStatus =
  | 'PLACED'
  | 'CONFIRMED'
  | 'PACKED'
  | 'SHIPPED'
  | 'DELIVERED'
  | 'CANCELLED'
  | 'REJECTED';

export type PaymentStatus = 'PENDING' | 'PAID' | 'FAILED';

export interface OrderRecord {
  id: string;
  userId: string;
  orderNumber: string;
  orderType: 'CUSTOMER' | 'DEALER';
  customerName: string;
  customerEmail: string;
  customerPhone: string;
  deliveryAddress: string;
  latitude: number;
  longitude: number;
  items: OrderLineItem[];
  itemCount: number;
  subtotal: number;
  discountAmount: number;
  deliveryFee: number;
  totalAmount: number;
  paymentMethod: 'RAZORPAY_TEST' | 'CASH_ON_DELIVERY' | 'DEALER_INVOICE';
  paymentStatus: PaymentStatus;
  razorpayPaymentId?: string;
  razorpayOrderId?: string;
  orderStatus: OrderStatus;
  emailStatus: string;
  smsStatus: string;
  createdAt?: Timestamp;
  updatedAt?: Timestamp;
}

export type DealerStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export interface DealerAccount {
  id: string;
  userId: string;
  businessName: string;
  ownerName: string;
  email: string;
  phone: string;
  gstNumber: string;
  city: string;
  address: string;
  status: DealerStatus;
  adminNotes?: string;
  createdAt?: Timestamp;
  updatedAt?: Timestamp;
}

export interface CustomerProfile {
  id: string;
  userId: string;
  fullName: string;
  email: string;
  phone: string;
  photoUrl?: string;
  referralCode: string;
  referralCredits: number;
  createdAt?: Timestamp;
  updatedAt?: Timestamp;
}

export type ServiceStatus = 'REQUESTED' | 'ASSIGNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';

export interface ServiceBooking {
  id: string;
  userId: string;
  bookingCode: string;
  customerName: string;
  customerPhone: string;
  customerEmail: string;
  serviceCategory: string;
  purifierModel: string;
  preferredDate: string;
  address: string;
  latitude: number;
  longitude: number;
  notes: string;
  status: ServiceStatus;
  technicianName?: string;
  createdAt?: Timestamp;
  updatedAt?: Timestamp;
}
