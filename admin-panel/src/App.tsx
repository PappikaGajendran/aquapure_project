import React, { useEffect, useState } from 'react';
import { onAuthStateChanged, signInWithPopup, signOut, type User } from 'firebase/auth';
import {
  Droplets,
  LayoutDashboard,
  LogOut,
  Package,
  ShieldAlert,
  ShoppingCart,
  Store,
  Users,
  Wrench,
} from 'lucide-react';
import {
  ADMIN_EMAIL,
  auth,
  db,
  FIREBASE_DATABASE_ID,
  googleProvider,
  isFirebaseConfigured,
} from './firebase/config';
import {
  deleteProductWithWholesale,
  saveProductWithWholesale,
  seedFullCatalog,
  subscribeCustomers,
  subscribeDealerProducts,
  subscribeDealers,
  subscribeOrders,
  subscribeProducts,
  subscribeServiceBookings,
  updateDealerStatus,
  updateOrderStatus,
  updateServiceBooking,
} from './services/firestoreService';
import type {
  CustomerProfile,
  DealerAccount,
  DealerProduct,
  OrderRecord,
  Product,
  ServiceBooking,
} from './types';
import { DashboardPage } from './pages/DashboardPage';
import { ProductsPage } from './pages/ProductsPage';
import { OrdersPage } from './pages/OrdersPage';
import { DealersPage } from './pages/DealersPage';
import { ServicesPage } from './pages/ServicesPage';
import { CustomersPage } from './pages/CustomersPage';

type TabKey = 'dashboard' | 'customers' | 'products' | 'orders' | 'dealers' | 'services';

export const App: React.FC = () => {
  const [user, setUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(!isFirebaseConfigured);
  const [tab, setTab] = useState<TabKey>('dashboard');
  const [toast, setToast] = useState<string | null>(null);
  const [seeding, setSeeding] = useState(false);

  const [products, setProducts] = useState<Product[]>([]);
  const [dealerProducts, setDealerProducts] = useState<Record<string, DealerProduct>>({});
  const [orders, setOrders] = useState<OrderRecord[]>([]);
  const [dealers, setDealers] = useState<DealerAccount[]>([]);
  const [customers, setCustomers] = useState<CustomerProfile[]>([]);
  const [bookings, setBookings] = useState<ServiceBooking[]>([]);

  const showToast = (msg: string) => {
    setToast(msg);
    window.setTimeout(() => setToast(null), 4000);
  };

  useEffect(() => {
    if (!auth) return;
    return onAuthStateChanged(auth, (u) => {
      setUser(u);
      setAuthReady(true);
    });
  }, []);

  const isAuthorizedAdmin =
    Boolean(user?.emailVerified) && user?.email?.toLowerCase() === ADMIN_EMAIL;

  useEffect(() => {
    if (!db || !isAuthorizedAdmin) return;
    const onErr = (err: Error) => showToast(`Firestore error: ${err.message}`);
    const unsubs = [
      subscribeProducts(db, setProducts, onErr),
      subscribeDealerProducts(db, setDealerProducts, onErr),
      subscribeOrders(db, setOrders, onErr),
      subscribeDealers(db, setDealers, onErr),
      subscribeCustomers(db, setCustomers, onErr),
      subscribeServiceBookings(db, setBookings, onErr),
    ];
    return () => unsubs.forEach((u) => u());
  }, [isAuthorizedAdmin]);

  if (!isFirebaseConfigured || !auth || !db) {
    return (
      <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center', padding: 24 }}>
        <div className="card" style={{ maxWidth: 560 }}>
          <h2 style={{ marginTop: 0 }}>AquaPure Admin Panel • Setup Required</h2>
          <p style={{ color: 'var(--aq-muted)', lineHeight: 1.55 }}>
            Configure <code>/admin-panel/.env</code> (or Vercel Environment Variables) using{' '}
            <code>.env.example</code> with your Firebase Web API Key &amp; App ID so this console
            connects to the shared Firestore database:
          </p>
          <pre
            className="mono"
            style={{ background: '#f1f5f9', padding: 12, borderRadius: 10, fontSize: 12, overflowX: 'auto' }}
          >
            {`Project: gen-lang-client-0612915238\nDatabase: ${FIREBASE_DATABASE_ID}\nAdmin Email: ${ADMIN_EMAIL}`}
          </pre>
        </div>
      </div>
    );
  }

  const activeAuth = auth;
  const activeDb = db;

  if (!authReady) {
    return (
      <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}>
        <div>Connecting to AquaPure Admin...</div>
      </div>
    );
  }

  if (!user || !isAuthorizedAdmin) {
    return (
      <div
        style={{
          minHeight: '100vh',
          display: 'grid',
          placeItems: 'center',
          padding: 24,
          background: 'linear-gradient(135deg, #003e78 0%, #0060b4 55%, #0891b2 100%)',
        }}
      >
        <div className="card" style={{ maxWidth: 440, width: '100%', textAlign: 'center', padding: 28 }}>
          <div
            style={{
              width: 56,
              height: 56,
              borderRadius: 16,
              background: 'var(--aq-primary-soft)',
              color: 'var(--aq-primary)',
              display: 'grid',
              placeItems: 'center',
              margin: '0 auto 14px',
            }}
          >
            <Droplets size={30} />
          </div>
          <h2 style={{ margin: '0 0 6px' }}>AquaPure Admin Console</h2>
          <p style={{ margin: '0 0 18px', color: 'var(--aq-muted)', fontSize: 14 }}>
            Sign in with authorized admin Google account (<strong>{ADMIN_EMAIL}</strong>)
          </p>
          {user && !isAuthorizedAdmin && (
            <div
              style={{
                background: 'var(--aq-danger-soft)',
                color: 'var(--aq-danger)',
                padding: 10,
                borderRadius: 10,
                fontSize: 13,
                marginBottom: 14,
                display: 'flex',
                alignItems: 'center',
                gap: 8,
              }}
            >
              <ShieldAlert size={18} />
              <span>Signed in as {user.email}, which does not match Admin access.</span>
            </div>
          )}
          <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
            <button
              className="btn btn-primary"
              onClick={async () => {
                try {
                  await signInWithPopup(activeAuth, googleProvider);
                } catch (err) {
                  showToast(err instanceof Error ? err.message : 'Sign-in failed');
                }
              }}
            >
              Sign in with Google
            </button>
            {user && (
              <button className="btn btn-outline" onClick={() => void signOut(activeAuth)}>
                Sign out
              </button>
            )}
          </div>
        </div>
      </div>
    );
  }

  const pendingOrdersCount = orders.filter((o) => o.orderStatus === 'PLACED').length;
  const pendingDealersCount = dealers.filter((d) => d.status === 'PENDING').length;
  const openServicesCount = bookings.filter((b) => b.status === 'REQUESTED').length;

  const navItems: Array<{ key: TabKey; label: string; icon: React.ReactNode; badge?: number }> = [
    { key: 'dashboard', label: 'Dashboard', icon: <LayoutDashboard size={18} /> },
    { key: 'customers', label: 'Customers', icon: <Users size={18} /> },
    { key: 'products', label: 'Products (56+)', icon: <Package size={18} /> },
    { key: 'orders', label: 'Orders', icon: <ShoppingCart size={18} />, badge: pendingOrdersCount },
    { key: 'dealers', label: 'Dealers', icon: <Store size={18} />, badge: pendingDealersCount },
    { key: 'services', label: 'Service Desk', icon: <Wrench size={18} />, badge: openServicesCount },
  ];

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div>
          <div className="brand-box">
            <div className="brand-badge">
              <Droplets size={22} />
            </div>
            <div>
              <div className="brand-font" style={{ fontSize: 18, fontWeight: 700 }}>
                AquaPure
              </div>
              <div style={{ fontSize: 11.5, opacity: 0.78 }}>Admin Operations</div>
            </div>
          </div>

          {navItems.map((n) => (
            <button
              key={n.key}
              className={`nav-item ${tab === n.key ? 'active' : ''}`}
              onClick={() => setTab(n.key)}
            >
              {n.icon}
              <span>{n.label}</span>
              {n.badge ? <span className="nav-badge">{n.badge}</span> : null}
            </button>
          ))}
        </div>

        <div style={{ borderTop: '1px solid rgba(255,255,255,0.16)', paddingTop: 14 }}>
          <div style={{ fontSize: 12, opacity: 0.85, marginBottom: 10 }}>{user.email}</div>
          <button
            className="nav-item"
            style={{ background: 'rgba(255,255,255,0.12)' }}
            onClick={() => void signOut(activeAuth)}
          >
            <LogOut size={16} /> Sign Out
          </button>
        </div>
      </aside>

      <div className="main-area">
        <div className="mobile-nav">
          {navItems.map((n) => (
            <button
              key={n.key}
              className={`nav-item ${tab === n.key ? 'active' : ''}`}
              onClick={() => setTab(n.key)}
            >
              {n.icon}
              <span>{n.label}</span>
            </button>
          ))}
        </div>

        <header className="topbar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span className="live-dot" />
            <span style={{ fontWeight: 600, fontSize: 14 }}>
              Connected to Firestore ({FIREBASE_DATABASE_ID.slice(0, 26)}...)
            </span>
          </div>
          <div style={{ fontSize: 13, color: 'var(--aq-muted)' }}>
            Admin: <strong>{user.displayName || user.email}</strong>
          </div>
        </header>

        <main className="content">
          {tab === 'dashboard' && (
            <DashboardPage
              customers={customers}
              dealers={dealers}
              orders={orders}
              products={products}
              bookings={bookings}
              seeding={seeding}
              onSeedCatalog={async () => {
                setSeeding(true);
                try {
                  const count = await seedFullCatalog(activeDb);
                  showToast(`Synced ${count} AquaPure products & wholesale records.`);
                } catch (err) {
                  showToast(err instanceof Error ? err.message : 'Seed failed');
                } finally {
                  setSeeding(false);
                }
              }}
            />
          )}

          {tab === 'customers' && (
            <CustomersPage customers={customers} orders={orders} />
          )}

          {tab === 'products' && (
            <ProductsPage
              products={products}
              dealerProducts={dealerProducts}
              onNotify={showToast}
              onSave={async (prod, wholesale, isNew) => {
                await saveProductWithWholesale(activeDb, prod, wholesale, isNew);
                showToast(`${prod.name} saved.`);
              }}
              onDelete={async (id) => {
                await deleteProductWithWholesale(activeDb, id);
                showToast('Product deleted.');
              }}
            />
          )}

          {tab === 'orders' && (
            <OrdersPage
              orders={orders}
              onNotify={showToast}
              onUpdateOrder={async (order, oStatus, pStatus) => {
                await updateOrderStatus(activeDb, order, oStatus, pStatus);
                showToast(`Order ${order.orderNumber} updated to ${oStatus}.`);
              }}
            />
          )}

          {tab === 'dealers' && (
            <DealersPage
              dealers={dealers}
              onNotify={showToast}
              onUpdateDealer={async (dealer, status, notes) => {
                await updateDealerStatus(activeDb, dealer, status, notes);
                showToast(`Dealer ${dealer.businessName} marked ${status}.`);
              }}
            />
          )}

          {tab === 'services' && (
            <ServicesPage
              bookings={bookings}
              onNotify={showToast}
              onUpdateBooking={async (booking, status, tech) => {
                await updateServiceBooking(activeDb, booking, status, tech);
                showToast(`Booking ${booking.bookingCode} updated.`);
              }}
            />
          )}
        </main>
      </div>

      {toast && <div className="toast">{toast}</div>}
    </div>
  );
};

export default App;
