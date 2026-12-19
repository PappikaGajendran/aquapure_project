import React, { useMemo, useState } from 'react';
import { Eye, X } from 'lucide-react';
import type { OrderRecord, OrderStatus, PaymentStatus } from '../types';

interface Props {
  orders: OrderRecord[];
  onNotify: (msg: string) => void;
  onUpdateOrder: (
    order: OrderRecord,
    orderStatus: OrderStatus,
    paymentStatus: PaymentStatus
  ) => Promise<void>;
}

const ORDER_STATUSES: OrderStatus[] = [
  'PLACED',
  'CONFIRMED',
  'PACKED',
  'SHIPPED',
  'DELIVERED',
  'CANCELLED',
  'REJECTED',
];

const PAYMENT_STATUSES: PaymentStatus[] = ['PENDING', 'PAID', 'FAILED'];

export const OrdersPage: React.FC<Props> = ({ orders, onNotify, onUpdateOrder }) => {
  const [typeFilter, setTypeFilter] = useState<'ALL' | 'CUSTOMER' | 'DEALER'>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [nextOrderStatus, setNextOrderStatus] = useState<OrderStatus>('CONFIRMED');
  const [nextPaymentStatus, setNextPaymentStatus] = useState<PaymentStatus>('PAID');
  const [saving, setSaving] = useState(false);

  const selected = selectedId ? orders.find((o) => o.id === selectedId) ?? null : null;

  const filtered = useMemo(() => {
    return orders.filter((o) => {
      const tOk = typeFilter === 'ALL' || o.orderType === typeFilter;
      const sOk = statusFilter === 'ALL' || o.orderStatus === statusFilter;
      return tOk && sOk;
    });
  }, [orders, typeFilter, statusFilter]);

  const openDetails = (o: OrderRecord) => {
    setSelectedId(o.id);
    setNextOrderStatus(o.orderStatus);
    setNextPaymentStatus(o.paymentStatus);
  };

  const applyOrderUpdate = async (
    order: OrderRecord,
    oStatus: OrderStatus,
    pStatus: PaymentStatus
  ) => {
    setSaving(true);
    try {
      await onUpdateOrder(order, oStatus, pStatus);
      setSelectedId(null);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to update order status.');
    } finally {
      setSaving(false);
    }
  };

  const statusPill = (status: OrderStatus) => {
    if (status === 'DELIVERED') return 'pill-green';
    if (status === 'CANCELLED' || status === 'REJECTED') return 'pill-red';
    if (status === 'PLACED') return 'pill-amber';
    return 'pill-blue';
  };

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 12, marginBottom: 16 }}>
        <div>
          <h2 style={{ margin: 0 }}>Real-Time Order Management</h2>
          <p style={{ margin: '4px 0 0', color: 'var(--aq-muted)', fontSize: 13.5 }}>
            Live Firestore listener • New Android orders appear automatically without refresh
          </p>
        </div>
        <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
          <span className="pill pill-green">
            <span className="live-dot" /> Live Stream
          </span>
        </div>
      </div>

      <div className="card" style={{ marginBottom: 16, display: 'flex', gap: 10, flexWrap: 'wrap' }}>
        {(['ALL', 'CUSTOMER', 'DEALER'] as const).map((t) => (
          <button
            key={t}
            className={`btn btn-sm ${typeFilter === t ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => setTypeFilter(t)}
          >
            {t === 'ALL' ? `All (${orders.length})` : `${t} Orders`}
          </button>
        ))}
        <select
          className="select"
          style={{ width: 200, marginLeft: 'auto' }}
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
        >
          <option value="ALL">All Statuses</option>
          {ORDER_STATUSES.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
      </div>

      <div className="card">
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Order #</th>
                <th>Type</th>
                <th>Customer / Dealer</th>
                <th>Items</th>
                <th>Total</th>
                <th>Payment</th>
                <th>Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {filtered.length === 0 && (
                <tr>
                  <td colSpan={8} style={{ textAlign: 'center', padding: 28, color: 'var(--aq-muted)' }}>
                    No orders matching filter.
                  </td>
                </tr>
              )}
              {filtered.map((o) => (
                <tr key={o.id}>
                  <td className="mono" style={{ fontWeight: 600 }}>
                    {o.orderNumber}
                  </td>
                  <td>
                    <span className={`pill ${o.orderType === 'DEALER' ? 'pill-amber' : 'pill-blue'}`}>
                      {o.orderType}
                    </span>
                  </td>
                  <td>
                    <div style={{ fontWeight: 600 }}>{o.customerName}</div>
                    <div style={{ fontSize: 12, color: 'var(--aq-muted)' }}>{o.customerPhone}</div>
                  </td>
                  <td>{o.itemCount}</td>
                  <td style={{ fontWeight: 700 }}>₹{o.totalAmount.toLocaleString('en-IN')}</td>
                  <td>
                    <span className={`pill ${o.paymentStatus === 'PAID' ? 'pill-green' : 'pill-amber'}`}>
                      {o.paymentMethod === 'RAZORPAY_TEST' ? 'Razorpay' : o.paymentMethod} • {o.paymentStatus}
                    </span>
                  </td>
                  <td>
                    <span className={`pill ${statusPill(o.orderStatus)}`}>{o.orderStatus}</span>
                  </td>
                  <td>
                    <button className="btn btn-outline btn-sm" onClick={() => openDetails(o)}>
                      <Eye size={14} /> Manage
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {selected && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
              <div>
                <h3 style={{ margin: 0 }} className="mono">
                  {selected.orderNumber}
                </h3>
                <div style={{ fontSize: 12.5, color: 'var(--aq-muted)' }}>
                  {selected.orderType} • {selected.customerName} ({selected.customerEmail})
                </div>
              </div>
              <button className="btn btn-outline btn-sm" onClick={() => setSelectedId(null)}>
                <X size={16} />
              </button>
            </div>

            <div style={{ background: 'var(--aq-bg)', padding: 12, borderRadius: 12, marginBottom: 14, fontSize: 13 }}>
              <div>
                <strong>Delivery:</strong> {selected.deliveryAddress}
              </div>
              <div>
                <strong>Coordinates:</strong> {selected.latitude.toFixed(4)}, {selected.longitude.toFixed(4)}
              </div>
              <div>
                <strong>Alerts:</strong> Email ({selected.emailStatus}) • SMS ({selected.smsStatus})
              </div>
              {selected.razorpayPaymentId && (
                <div className="mono">
                  <strong>Razorpay ID:</strong> {selected.razorpayPaymentId}
                </div>
              )}
            </div>

            <h4 style={{ margin: '0 0 8px' }}>Ordered Items</h4>
            <div style={{ border: '1px solid var(--aq-border)', borderRadius: 12, padding: 10, marginBottom: 16 }}>
              {selected.items.map((it, idx) => (
                <div
                  key={idx}
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    padding: '6px 0',
                    borderBottom: idx < selected.items.length - 1 ? '1px solid #eef4fa' : 'none',
                  }}
                >
                  <span>
                    {it.name} × {it.qty}
                  </span>
                  <strong>₹{(it.unitPrice * it.qty).toLocaleString('en-IN')}</strong>
                </div>
              ))}
              <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 10, fontWeight: 700 }}>
                <span>Total Amount</span>
                <span>₹{selected.totalAmount.toLocaleString('en-IN')}</span>
              </div>
            </div>

            <div className="form-grid" style={{ marginBottom: 14 }}>
              <div>
                <label style={{ fontSize: 12, fontWeight: 600 }}>Order Status</label>
                <select
                  className="select"
                  value={nextOrderStatus}
                  onChange={(e) => setNextOrderStatus(e.target.value as OrderStatus)}
                >
                  {ORDER_STATUSES.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label style={{ fontSize: 12, fontWeight: 600 }}>Payment Status</label>
                <select
                  className="select"
                  value={nextPaymentStatus}
                  onChange={(e) => setNextPaymentStatus(e.target.value as PaymentStatus)}
                >
                  {PAYMENT_STATUSES.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 8 }}>
              <div style={{ display: 'flex', gap: 8 }}>
                <button
                  className="btn btn-success btn-sm"
                  disabled={saving}
                  onClick={() => void applyOrderUpdate(selected, 'CONFIRMED', nextPaymentStatus)}
                >
                  Accept Order
                </button>
                <button
                  className="btn btn-danger btn-sm"
                  disabled={saving}
                  onClick={() => void applyOrderUpdate(selected, 'REJECTED', nextPaymentStatus)}
                >
                  Reject Order
                </button>
              </div>
              <button
                className="btn btn-primary"
                disabled={saving}
                onClick={() => void applyOrderUpdate(selected, nextOrderStatus, nextPaymentStatus)}
              >
                {saving ? 'Updating...' : 'Save Status Update'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
