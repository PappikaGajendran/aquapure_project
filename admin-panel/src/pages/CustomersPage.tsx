import React, { useMemo, useState } from 'react';
import { Eye, Search, Users, X } from 'lucide-react';
import type { CustomerProfile, OrderRecord } from '../types';

interface Props {
  customers: CustomerProfile[];
  orders: OrderRecord[];
}

export const CustomersPage: React.FC<Props> = ({ customers, orders }) => {
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState<string | null>(null);

  const statsByUser = useMemo(() => {
    const map: Record<string, { count: number; spent: number; customerOrders: OrderRecord[] }> = {};
    for (const order of orders) {
      if (!order.userId) continue;
      if (!map[order.userId]) {
        map[order.userId] = { count: 0, spent: 0, customerOrders: [] };
      }
      map[order.userId].count += 1;
      if (order.orderStatus !== 'CANCELLED' && order.orderStatus !== 'REJECTED') {
        map[order.userId].spent += Number(order.totalAmount) || 0;
      }
      map[order.userId].customerOrders.push(order);
    }
    return map;
  }, [orders]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return customers.filter((c) => {
      if (!q) return true;
      return (
        (c.fullName || '').toLowerCase().includes(q) ||
        (c.email || '').toLowerCase().includes(q) ||
        (c.phone || '').toLowerCase().includes(q) ||
        (c.referralCode || '').toLowerCase().includes(q) ||
        c.userId.toLowerCase().includes(q)
      );
    });
  }, [customers, search]);

  const selectedCustomer = selectedId ? customers.find((c) => c.id === selectedId) ?? null : null;
  const selectedStats = selectedCustomer
    ? statsByUser[selectedCustomer.userId] ?? { count: 0, spent: 0, customerOrders: [] }
    : null;

  const totalSpentAll = Object.values(statsByUser).reduce((sum, s) => sum + s.spent, 0);

  return (
    <div>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: 12,
          marginBottom: 16,
        }}
      >
        <div>
          <h2 style={{ margin: 0 }}>Customer Directory</h2>
          <p style={{ margin: '4px 0 0', color: 'var(--aq-muted)', fontSize: 13.5 }}>
            {customers.length} registered accounts • Active customer spend ₹
            {Math.round(totalSpentAll).toLocaleString('en-IN')}
          </p>
        </div>
        <span className="pill pill-blue">
          <Users size={14} /> {customers.length} Customers
        </span>
      </div>

      <div className="card" style={{ marginBottom: 16 }}>
        <div style={{ position: 'relative' }}>
          <Search
            size={16}
            style={{ position: 'absolute', left: 12, top: 12, color: 'var(--aq-muted)' }}
          />
          <input
            className="input"
            style={{ paddingLeft: 36 }}
            placeholder="Search by customer name, email, phone, or referral code..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
      </div>

      <div className="card">
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Customer</th>
                <th>Phone</th>
                <th>Referral Code</th>
                <th>Credits</th>
                <th>Orders</th>
                <th>Total Spent</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {filtered.length === 0 && (
                <tr>
                  <td colSpan={7} style={{ textAlign: 'center', padding: 28, color: 'var(--aq-muted)' }}>
                    No customer profiles match this filter.
                  </td>
                </tr>
              )}
              {filtered.map((c) => {
                const st = statsByUser[c.userId] ?? { count: 0, spent: 0, customerOrders: [] };
                return (
                  <tr key={c.id}>
                    <td>
                      <div style={{ fontWeight: 600 }}>{c.fullName || 'Unnamed Customer'}</div>
                      <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>{c.email}</div>
                    </td>
                    <td>{c.phone || '—'}</td>
                    <td className="mono" style={{ fontSize: 12.5 }}>
                      {c.referralCode || '—'}
                    </td>
                    <td>₹{Number(c.referralCredits || 0).toLocaleString('en-IN')}</td>
                    <td>
                      <span className="pill pill-blue">{st.count}</span>
                    </td>
                    <td style={{ fontWeight: 600 }}>
                      ₹{Math.round(st.spent).toLocaleString('en-IN')}
                    </td>
                    <td>
                      <button
                        className="btn btn-outline btn-sm"
                        onClick={() => setSelectedId(c.id)}
                      >
                        <Eye size={14} /> View
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      {selectedCustomer && selectedStats && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                marginBottom: 14,
              }}
            >
              <div>
                <h3 style={{ margin: 0 }}>{selectedCustomer.fullName || 'Customer Details'}</h3>
                <div style={{ fontSize: 12.5, color: 'var(--aq-muted)' }}>
                  {selectedCustomer.email} • UID: <span className="mono">{selectedCustomer.userId}</span>
                </div>
              </div>
              <button className="btn btn-outline btn-sm" onClick={() => setSelectedId(null)}>
                <X size={16} />
              </button>
            </div>

            <div
              style={{
                background: 'var(--aq-bg)',
                padding: 12,
                borderRadius: 12,
                marginBottom: 16,
                fontSize: 13,
                display: 'grid',
                gap: 4,
              }}
            >
              <div>
                <strong>Phone:</strong> {selectedCustomer.phone || 'Not provided'}
              </div>
              <div>
                <strong>Referral Code:</strong>{' '}
                <span className="mono">{selectedCustomer.referralCode || '—'}</span> •{' '}
                <strong>Credits:</strong> ₹
                {Number(selectedCustomer.referralCredits || 0).toLocaleString('en-IN')}
              </div>
              <div>
                <strong>Orders Placed:</strong> {selectedStats.count} •{' '}
                <strong>Active Spend:</strong> ₹
                {Math.round(selectedStats.spent).toLocaleString('en-IN')}
              </div>
            </div>

            <h4 style={{ margin: '0 0 8px' }}>Order History</h4>
            {selectedStats.customerOrders.length === 0 ? (
              <div
                style={{
                  border: '1px solid var(--aq-border)',
                  borderRadius: 12,
                  padding: 16,
                  textAlign: 'center',
                  color: 'var(--aq-muted)',
                  fontSize: 13,
                }}
              >
                No orders placed by this customer yet.
              </div>
            ) : (
              <div style={{ border: '1px solid var(--aq-border)', borderRadius: 12, padding: 10 }}>
                {selectedStats.customerOrders.map((o, idx) => (
                  <div
                    key={o.id}
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      gap: 10,
                      padding: '8px 4px',
                      borderBottom:
                        idx < selectedStats.customerOrders.length - 1 ? '1px solid #eef4fa' : 'none',
                      fontSize: 13,
                    }}
                  >
                    <div>
                      <div className="mono" style={{ fontWeight: 600 }}>
                        {o.orderNumber}
                      </div>
                      <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>
                        {o.itemCount} item(s) • {o.paymentMethod} • {o.paymentStatus}
                      </div>
                    </div>
                    <div style={{ textAlign: 'right' }}>
                      <div style={{ fontWeight: 700 }}>
                        ₹{Number(o.totalAmount || 0).toLocaleString('en-IN')}
                      </div>
                      <span
                        className={`pill ${
                          o.orderStatus === 'DELIVERED'
                            ? 'pill-green'
                            : o.orderStatus === 'CANCELLED' || o.orderStatus === 'REJECTED'
                              ? 'pill-red'
                              : o.orderStatus === 'PLACED'
                                ? 'pill-amber'
                                : 'pill-blue'
                        }`}
                      >
                        {o.orderStatus}
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
