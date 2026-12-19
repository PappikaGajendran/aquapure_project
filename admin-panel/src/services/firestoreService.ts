import {
  collection,
  deleteField,
  doc,
  onSnapshot,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch,
  type Firestore,
} from 'firebase/firestore';
import { SEED_CATALOG_56 } from '../data/seedCatalog';
import type {
  CustomerProfile,
  DealerAccount,
  DealerProduct,
  DealerStatus,
  OrderRecord,
  OrderStatus,
  PaymentStatus,
  Product,
  ServiceBooking,
  ServiceStatus,
} from '../types';

export function subscribeProducts(
  db: Firestore,
  onData: (items: Product[]) => void,
  onError: (err: Error) => void
) {
  return onSnapshot(
    collection(db, 'products'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<Product, 'id'>) }));
      list.sort((a, b) => a.category.localeCompare(b.category) || a.sku.localeCompare(b.sku));
      onData(list);
    },
    (err) => onError(err)
  );
}

export function subscribeDealerProducts(
  db: Firestore,
  onData: (map: Record<string, DealerProduct>) => void,
  onError: (err: Error) => void
) {
  return onSnapshot(
    collection(db, 'dealerProducts'),
    (snap) => {
      const map: Record<string, DealerProduct> = {};
      snap.docs.forEach((d) => {
        map[d.id] = { id: d.id, ...(d.data() as Omit<DealerProduct, 'id'>) };
      });
      onData(map);
    },
    (err) => onError(err)
  );
}

export function subscribeOrders(
  db: Firestore,
  onData: (items: OrderRecord[]) => void,
  onError: (err: Error) => void
) {
  return onSnapshot(
    collection(db, 'orders'),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<OrderRecord, 'id'>) }));
      list.sort(
        (a, b) =>
          (b.createdAt?.seconds ?? Number.MAX_SAFE_INTEGER) -
          (a.createdAt?.seconds ?? Number.MAX_SAFE_INTEGER)
      );
      onData(list);
    },
    (err) => onError(err)
  );
}

export function subscribeDealers(
  db: Firestore,
  onData: (items: DealerAccount[]) => void,
  onError: (err: Error) => void
) {
  return onSnapshot(
    collection(db, 'dealers'),
    (snap) => {
      const list = snap.docs.map((d) => ({
        id: d.id,
        ...(d.data() as Omit<DealerAccount, 'id'>),
      }));
      list.sort(
        (a, b) =>
          (b.createdAt?.seconds ?? Number.MAX_SAFE_INTEGER) -
          (a.createdAt?.seconds ?? Number.MAX_SAFE_INTEGER)
      );
      onData(list);
    },
    (err) => onError(err)
  );
}

export function subscribeCustomers(
  db: Firestore,
  onData: (items: CustomerProfile[]) => void,
  onError: (err: Error) => void
) {
  return onSnapshot(
    collection(db, 'customers'),
    (snap) => {
      const list = snap.docs.map((d) => ({
        id: d.id,
        ...(d.data() as Omit<CustomerProfile, 'id'>),
      }));
      onData(list);
    },
    (err) => onError(err)
  );
}

export function subscribeServiceBookings(
  db: Firestore,
  onData: (items: ServiceBooking[]) => void,
  onError: (err: Error) => void
) {
  return onSnapshot(
    collection(db, 'serviceBookings'),
    (snap) => {
      const list = snap.docs.map((d) => ({
        id: d.id,
        ...(d.data() as Omit<ServiceBooking, 'id'>),
      }));
      list.sort(
        (a, b) =>
          (b.createdAt?.seconds ?? Number.MAX_SAFE_INTEGER) -
          (a.createdAt?.seconds ?? Number.MAX_SAFE_INTEGER)
      );
      onData(list);
    },
    (err) => onError(err)
  );
}

async function pushUserNotification(
  db: Firestore,
  userId: string,
  title: string,
  body: string,
  type: 'ORDER' | 'PAYMENT' | 'DELIVERY' | 'SERVICE' | 'DEALER',
  referenceId: string
) {
  if (!userId) return;
  const notifId = `notif_${Date.now()}_${Math.floor(Math.random() * 1000)}`;
  await setDoc(doc(db, 'customers', userId, 'notifications', notifId), {
    userId,
    title: title.slice(0, 140),
    body: body.slice(0, 500),
    type,
    referenceId: referenceId.slice(0, 128),
    readFlag: false,
    createdAt: serverTimestamp(),
  });
}

export async function saveProductWithWholesale(
  db: Firestore,
  product: Omit<Product, 'createdAt' | 'updatedAt'>,
  wholesale: {
    wholesalePrice: number;
    minBulkQty: number;
    bulkTierQty: number;
    bulkTierDiscountPercent: number;
  },
  isNew: boolean
) {
  const safeId = product.id.replace(/[^a-zA-Z0-9_-]/g, '_');
  const trimmedName = product.name.trim();
  const trimmedSku = product.sku.trim();
  const trimmedDesc = product.description.trim();
  const customerPrice = Number(product.customerPrice);
  const wholesalePrice = Number(wholesale.wholesalePrice);
  const stockQuantity = Math.max(0, Math.round(Number(product.stockQuantity)));
  const minBulkQty = Math.max(1, Math.min(500, Math.round(Number(wholesale.minBulkQty || 5))));
  const bulkTierQty = Math.max(
    minBulkQty,
    Math.min(1000, Math.round(Number(wholesale.bulkTierQty || Math.max(minBulkQty, 15))))
  );
  const bulkTierDiscountPercent = Math.min(
    50,
    Math.max(0, Number(wholesale.bulkTierDiscountPercent || 0))
  );

  if (trimmedName.length < 2 || trimmedName.length > 140) {
    throw new Error('Product name must be between 2 and 140 characters.');
  }
  if (trimmedSku.length < 3 || trimmedSku.length > 40) {
    throw new Error('SKU must be between 3 and 40 characters.');
  }
  if (trimmedDesc.length < 5 || trimmedDesc.length > 2000) {
    throw new Error('Description must be between 5 and 2000 characters.');
  }
  if (!Number.isFinite(customerPrice) || customerPrice <= 0 || customerPrice > 1000000) {
    throw new Error('Customer price must be between ₹1 and ₹10,00,000.');
  }
  if (!Number.isFinite(wholesalePrice) || wholesalePrice <= 0 || wholesalePrice >= customerPrice) {
    throw new Error('Dealer wholesale price must be greater than ₹0 and lower than customer price.');
  }
  if (!Number.isFinite(stockQuantity) || stockQuantity < 0 || stockQuantity > 100000) {
    throw new Error('Stock quantity must be between 0 and 100,000.');
  }

  const prodRef = doc(db, 'products', safeId);
  const dpRef = doc(db, 'dealerProducts', safeId);
  const payload: Record<string, unknown> = {
    name: trimmedName,
    sku: trimmedSku,
    description: trimmedDesc,
    category: product.category,
    customerPrice,
    stockQuantity,
    rating: Math.min(5, Math.max(0, Number(product.rating ?? 4.5))),
    reviewCount: Math.max(0, Math.round(Number(product.reviewCount ?? 0))),
    available: Boolean(product.available && stockQuantity > 0),
    imageKey: product.imageKey || 'ic_prod_ro_wall',
    stages: (product.stages.trim() || 'Multi-Stage Filtration').slice(0, 120),
    capacity: (product.capacity.trim() || 'Standard').slice(0, 80),
    warrantyMonths: Math.min(120, Math.max(0, Math.round(Number(product.warrantyMonths ?? 12)))),
    featured: Boolean(product.featured),
    bestSeller: Boolean(product.bestSeller),
    recentlyAdded: Boolean(product.recentlyAdded),
    recommended: Boolean(product.recommended),
    updatedAt: serverTimestamp(),
  };

  if (product.imageUrl && product.imageUrl.trim()) {
    payload.imageUrl = product.imageUrl.trim().slice(0, 600);
  } else if (!isNew) {
    payload.imageUrl = deleteField();
  }

  const batch = writeBatch(db);
  if (isNew) {
    payload.createdAt = serverTimestamp();
    batch.set(prodRef, payload);
  } else {
    batch.update(prodRef, payload);
  }

  batch.set(dpRef, {
    productId: safeId,
    sku: trimmedSku,
    wholesalePrice,
    minBulkQty,
    bulkTierQty,
    bulkTierDiscountPercent,
    updatedAt: serverTimestamp(),
  });

  await batch.commit();
}

export async function deleteProductWithWholesale(db: Firestore, productId: string) {
  const batch = writeBatch(db);
  batch.delete(doc(db, 'products', productId));
  batch.delete(doc(db, 'dealerProducts', productId));
  await batch.commit();
}

export async function seedFullCatalog(db: Firestore): Promise<number> {
  const chunkSize = 200; // 200 items * 2 docs = 400 writes per batch (< 500 Firestore limit)
  for (let i = 0; i < SEED_CATALOG_56.length; i += chunkSize) {
    const batch = writeBatch(db);
    const slice = SEED_CATALOG_56.slice(i, i + chunkSize);
    for (const item of slice) {
      batch.set(doc(db, 'products', item.id), {
        name: item.name,
        sku: item.sku,
        description: item.description,
        category: item.category,
        customerPrice: item.customerPrice,
        stockQuantity: item.stockQuantity,
        rating: item.rating,
        reviewCount: item.reviewCount,
        available: item.stockQuantity > 0,
        imageKey: item.imageKey,
        stages: item.stages,
        capacity: item.capacity,
        warrantyMonths: item.warrantyMonths,
        featured: Boolean(item.featured),
        bestSeller: Boolean(item.bestSeller),
        recentlyAdded: Boolean(item.recentlyAdded),
        recommended: Boolean(item.recommended),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      batch.set(doc(db, 'dealerProducts', item.id), {
        productId: item.id,
        sku: item.sku,
        wholesalePrice: item.wholesalePrice,
        minBulkQty: item.minBulkQty ?? 5,
        bulkTierQty: item.bulkTierQty ?? 15,
        bulkTierDiscountPercent: item.bulkTierDiscountPercent ?? 8,
        updatedAt: serverTimestamp(),
      });
    }
    await batch.commit();
  }
  return SEED_CATALOG_56.length;
}

export async function updateOrderStatus(
  db: Firestore,
  order: OrderRecord,
  orderStatus: OrderStatus,
  paymentStatus: PaymentStatus
) {
  await updateDoc(doc(db, 'orders', order.id), {
    orderStatus,
    paymentStatus,
    updatedAt: serverTimestamp(),
  });
  try {
    await pushUserNotification(
      db,
      order.userId,
      `Order ${order.orderNumber} • ${orderStatus}`,
      `Your order status is now ${orderStatus} (Payment: ${paymentStatus}).`,
      orderStatus === 'SHIPPED' || orderStatus === 'DELIVERED' ? 'DELIVERY' : 'ORDER',
      order.orderNumber
    );
  } catch (err) {
    console.warn('Order notification push failed:', err);
  }
}

export async function updateDealerStatus(
  db: Firestore,
  dealer: DealerAccount,
  status: DealerStatus,
  adminNotes: string
) {
  await updateDoc(doc(db, 'dealers', dealer.id), {
    status,
    adminNotes: adminNotes.trim().slice(0, 400),
    updatedAt: serverTimestamp(),
  });
  try {
    await pushUserNotification(
      db,
      dealer.userId,
      `Dealer Application ${status}`,
      status === 'APPROVED'
        ? `Congratulations ${dealer.businessName}! Wholesale pricing and B2B bulk ordering are now unlocked.`
        : `Dealer status updated to ${status}. ${adminNotes || ''}`,
      'DEALER',
      dealer.id
    );
  } catch (err) {
    console.warn('Dealer notification push failed:', err);
  }
}

export async function updateServiceBooking(
  db: Firestore,
  booking: ServiceBooking,
  status: ServiceStatus,
  technicianName: string
) {
  const payload: Record<string, unknown> = {
    status,
    updatedAt: serverTimestamp(),
  };
  if (technicianName.trim()) {
    payload.technicianName = technicianName.trim().slice(0, 100);
  }
  await updateDoc(doc(db, 'serviceBookings', booking.id), payload);
  try {
    await pushUserNotification(
      db,
      booking.userId,
      `Service ${booking.bookingCode} • ${status}`,
      technicianName.trim()
        ? `Technician ${technicianName.trim()} is ${status.toLowerCase().replace('_', ' ')} for ${booking.serviceCategory}.`
        : `Service booking ${booking.bookingCode} updated to ${status}.`,
      'SERVICE',
      booking.bookingCode
    );
  } catch (err) {
    console.warn('Service notification push failed:', err);
  }
}

export async function uploadProductImage(file: File): Promise<string> {
  const cloudName = import.meta.env.VITE_CLOUDINARY_CLOUD_NAME;
  const uploadPreset = import.meta.env.VITE_CLOUDINARY_UPLOAD_PRESET;
  const imgbbKey = import.meta.env.VITE_IMGBB_API_KEY;

  if (cloudName && uploadPreset) {
    const form = new FormData();
    form.append('file', file);
    form.append('upload_preset', uploadPreset);
    const res = await fetch(`https://api.cloudinary.com/v1_1/${cloudName}/image/upload`, {
      method: 'POST',
      body: form,
    });
    if (!res.ok) throw new Error(`Cloudinary upload failed (${res.status})`);
    const json = (await res.json()) as { secure_url?: string };
    if (!json.secure_url) throw new Error('Cloudinary did not return secure_url');
    return json.secure_url;
  }

  if (imgbbKey) {
    const form = new FormData();
    form.append('image', file);
    const res = await fetch(`https://api.imgbb.com/1/upload?key=${encodeURIComponent(imgbbKey)}`, {
      method: 'POST',
      body: form,
    });
    if (!res.ok) throw new Error(`ImgBB upload failed (${res.status})`);
    const json = (await res.json()) as { data?: { url?: string } };
    if (!json.data?.url) throw new Error('ImgBB did not return image URL');
    return json.data.url;
  }

  throw new Error(
    'Image hosting not configured. Set VITE_CLOUDINARY_CLOUD_NAME + VITE_CLOUDINARY_UPLOAD_PRESET or VITE_IMGBB_API_KEY in .env, or paste an image URL directly.'
  );
}
