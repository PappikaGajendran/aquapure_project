import React from 'react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  DatabaseZap,
  IndianRupee,
  ShoppingBag,
  Store,
  Users,
  Wrench,
} from 'lucide-react';
import {
  PRODUCT_CATEGORIES,
  type CustomerProfile,
  type DealerAccount,
  type OrderRecord,
  type Product,
  type ServiceBooking,
} from '../types';

interface Props {
  customers: CustomerProfile[];
  dealers: DealerAccount[];
  orders: OrderRecord[];
  products: Product[];
  bookings: ServiceBooking[];
  seeding: boolean;
  onSeedCatalog: () => void;
}

const CHART_COLORS = ['#0060b4', '#0891b2', '#0f8a5f', '#f59e0b', '#6366f1', '#ec4899'];

export const DashboardPage: React.FC<Props> = ({
  customers,
  dealers,
  orders,
  products,
  bookings,
  seeding,
  onSeedCatalog,
}) => {
  const pendingOrders = orders.filter((o) =>
    ['PLACED', 'CONFIRMED', 'PACKED', 'SHIPPED'].includes(o.orderStatus)
  ).length;
  const completedOrders = orders.filter((o) => o.orderStatus === 'DELIVERED').length;
  const totalRevenue = orders
    .filter((o) => o.orderStatus !== 'CANCELLED' && o.orderStatus !== 'REJECTED')
    .reduce((acc, o) => acc + (o.totalAmount || 0), 0);
  const activeServices = bookings.filter((b) =>
    ['REQUESTED', 'ASSIGNED', 'IN_PROGRESS'].includes(b.status)
  ).length;
  const pendingDealers = dealers.filter((d) => d.status === 'PENDING').length;
  const lowStockCount = products.filter((p) => p.stockQuantity > 0 && p.stockQuantity <= 10).length;
  const outOfStockCount = products.filter((p) => p.stockQuantity <= 0).length;

  const categoryStockData = PRODUCT_CATEGORIES.map((cat) => {
    const items = products.filter((p) => p.category === cat);
    return {
      name: cat.replace('Water ', '').replace('Filter ', ''),
      products: items.length,
      stock: items.reduce((s, p) => s + (p.stockQuantity || 0), 0),
    };
  });

  const orderStatusCounts = [
    { name: 'Placed', value: orders.filter((o) => o.orderStatus === 'PLACED').length },
    {
      name: 'Processing',
      value: orders.filter((o) => ['CONFIRMED', 'PACKED', 'SHIPPED'].includes(o.orderStatus)).length,
    },
    { name: 'Delivered', value: completedOrders },
    {
      name: 'Closed',
      value: orders.filter((o) => ['CANCELLED', 'REJECTED'].includes(o.orderStatus)).length,
    },
  ].filter((x) => x.value > 0);

  return (
    <div>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: 12,
          marginBottom: 18,
        }}
      >
        <div>
          <h2 style={{ margin: 0 }}>Executive Overview</h2>
          <p style={{ margin: '4px 0 0', color: 'var(--aq-muted)', fontSize: 13.5 }}>
            Real-time sync with AquaPure Android App • {products.length} active catalog items
          </p>
        </div>
        <button className="btn btn-primary" disabled={seeding} onClick={onSeedCatalog}>
          <DatabaseZap size={16} />
          {seeding ? 'Syncing 56 Products...' : 'Sync 56-Product Catalog'}
        </button>
      </div>

      <div className="kpi-grid">
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Total Customers</span>
            <Users size={18} color="#0060b4" />
          </div>
          <div className="kpi-value">{customers.length}</div>
          <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>Registered Google accounts</div>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Total Dealers</span>
            <Store size={18} color="#0891b2" />
          </div>
          <div className="kpi-value">{dealers.length}</div>
          <div style={{ fontSize: 12, color: pendingDealers > 0 ? 'var(--aq-warn)' : 'var(--aq-muted)' }}>
            {pendingDealers} pending approval
          </div>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Total Orders</span>
            <ShoppingBag size={18} color="#0060b4" />
          </div>
          <div className="kpi-value">{orders.length}</div>
          <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>
            {orders.filter((o) => o.orderType === 'DEALER').length} B2B bulk orders
          </div>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Pending Orders</span>
            <Clock size={18} color="#c26a00" />
          </div>
          <div className="kpi-value" style={{ color: 'var(--aq-warn)' }}>
            {pendingOrders}
          </div>
          <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>Awaiting fulfillment</div>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Completed Orders</span>
            <CheckCircle2 size={18} color="#0f8a5f" />
          </div>
          <div className="kpi-value" style={{ color: 'var(--aq-success)' }}>
            {completedOrders}
          </div>
          <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>Delivered successfully</div>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Revenue Summary</span>
            <IndianRupee size={18} color="#0060b4" />
          </div>
          <div className="kpi-value">₹{Math.round(totalRevenue).toLocaleString('en-IN')}</div>
          <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>Net active orders</div>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Service Requests</span>
            <Wrench size={18} color="#6366f1" />
          </div>
          <div className="kpi-value">{bookings.length}</div>
          <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>{activeServices} open tickets</div>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', color: 'var(--aq-muted)', fontSize: 13 }}>
            <span>Inventory Alerts</span>
            <AlertTriangle size={18} color={outOfStockCount > 0 ? '#c62828' : '#c26a00'} />
          </div>
          <div
            className="kpi-value"
            style={{ color: outOfStockCount > 0 ? 'var(--aq-danger)' : lowStockCount > 0 ? 'var(--aq-warn)' : 'var(--aq-success)' }}
          >
            {lowStockCount + outOfStockCount}
          </div>
          <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>
            {outOfStockCount} out of stock • {lowStockCount} low (≤10)
          </div>
        </div>
      </div>

      <div className="charts-grid">
        <div className="card">
          <h3 style={{ margin: '0 0 12px', fontSize: 16 }}>Inventory Depth by Category</h3>
          <div style={{ width: '100%', height: 260 }}>
            <ResponsiveContainer>
              <BarChart data={categoryStockData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#e5eef7" />
                <XAxis dataKey="name" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip />
                <Bar dataKey="stock" fill="#0060b4" radius={[6, 6, 0, 0]} name="Units in Stock" />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="card">
          <h3 style={{ margin: '0 0 12px', fontSize: 16 }}>Order Fulfillment Breakdown</h3>
          {orderStatusCounts.length === 0 ? (
            <div style={{ height: 260, display: 'grid', placeItems: 'center', color: 'var(--aq-muted)' }}>
              Orders placed from the Android app appear here instantaneously.
            </div>
          ) : (
            <div style={{ width: '100%', height: 260 }}>
              <ResponsiveContainer>
                <PieChart>
                  <Pie
                    data={orderStatusCounts}
                    dataKey="value"
                    nameKey="name"
                    cx="50%"
                    cy="50%"
                    innerRadius={55}
                    outerRadius={90}
                    paddingAngle={4}
                  >
                    {orderStatusCounts.map((_, idx) => (
                      <Cell key={idx} fill={CHART_COLORS[idx % CHART_COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip />
                </PieChart>
              </ResponsiveContainer>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
