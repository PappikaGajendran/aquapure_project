import React, { useState } from 'react';
import { Wrench } from 'lucide-react';
import type { ServiceBooking, ServiceStatus } from '../types';

interface Props {
  bookings: ServiceBooking[];
  onNotify: (msg: string) => void;
  onUpdateBooking: (
    booking: ServiceBooking,
    status: ServiceStatus,
    technicianName: string
  ) => Promise<void>;
}

const SERVICE_STATUSES: ServiceStatus[] = [
  'REQUESTED',
  'ASSIGNED',
  'IN_PROGRESS',
  'COMPLETED',
  'CANCELLED',
];

export const ServicesPage: React.FC<Props> = ({ bookings, onNotify, onUpdateBooking }) => {
  const [filter, setFilter] = useState<'ALL' | ServiceStatus>('ALL');
  const [techMap, setTechMap] = useState<Record<string, string>>({});
  const [statusMap, setStatusMap] = useState<Record<string, ServiceStatus>>({});
  const [busyId, setBusyId] = useState<string | null>(null);

  const filtered = bookings.filter((b) => filter === 'ALL' || b.status === filter);

  return (
    <div>
      <div style={{ marginBottom: 16 }}>
        <h2 style={{ margin: 0 }}>RO Service & Maintenance Desk</h2>
        <p style={{ margin: '4px 0 0', color: 'var(--aq-muted)', fontSize: 13.5 }}>
          Assign certified water technicians and push live service tracking updates to customers
        </p>
      </div>

      <div className="card" style={{ marginBottom: 16, display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        {(['ALL', ...SERVICE_STATUSES] as const).map((st) => (
          <button
            key={st}
            className={`btn btn-sm ${filter === st ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => setFilter(st)}
          >
            {st} ({st === 'ALL' ? bookings.length : bookings.filter((b) => b.status === st).length})
          </button>
        ))}
      </div>

      <div style={{ display: 'grid', gap: 14 }}>
        {filtered.length === 0 && (
          <div className="card" style={{ textAlign: 'center', color: 'var(--aq-muted)' }}>
            No service requests match this filter.
          </div>
        )}
        {filtered.map((b) => {
          const techVal = techMap[b.id] ?? b.technicianName ?? '';
          const statusVal = statusMap[b.id] ?? b.status;
          return (
            <div key={b.id} className="card">
              <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 8 }}>
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <Wrench size={16} color="#0060b4" />
                    <span className="mono" style={{ fontWeight: 700 }}>
                      {b.bookingCode}
                    </span>
                    <span className="pill pill-blue">{b.serviceCategory}</span>
                    <span
                      className={`pill ${
                        b.status === 'COMPLETED'
                          ? 'pill-green'
                          : b.status === 'CANCELLED'
                            ? 'pill-red'
                            : 'pill-amber'
                      }`}
                    >
                      {b.status}
                    </span>
                  </div>
                  <div style={{ marginTop: 6, fontSize: 13.5 }}>
                    <strong>{b.customerName}</strong> • {b.customerPhone} • Model: {b.purifierModel}
                  </div>
                  <div style={{ fontSize: 13, color: 'var(--aq-muted)', marginTop: 3 }}>
                    Preferred Date: <strong>{b.preferredDate}</strong> • Address: {b.address}
                  </div>
                  {b.notes && (
                    <div style={{ fontSize: 12.5, color: 'var(--aq-muted)', marginTop: 3 }}>
                      Notes: {b.notes}
                    </div>
                  )}
                </div>
              </div>

              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', marginTop: 14 }}>
                <input
                  className="input"
                  style={{ flex: '1 1 220px' }}
                  placeholder="Assign technician (e.g., Rajesh Kumar)"
                  value={techVal}
                  onChange={(e) => setTechMap({ ...techMap, [b.id]: e.target.value })}
                />
                <select
                  className="select"
                  style={{ width: 180 }}
                  value={statusVal}
                  onChange={(e) =>
                    setStatusMap({ ...statusMap, [b.id]: e.target.value as ServiceStatus })
                  }
                >
                  {SERVICE_STATUSES.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
                <button
                  className="btn btn-primary btn-sm"
                  disabled={busyId === b.id}
                  onClick={async () => {
                    setBusyId(b.id);
                    try {
                      await onUpdateBooking(b, statusVal, techVal);
                    } catch (err) {
                      onNotify(
                        err instanceof Error ? err.message : 'Failed to update service ticket.'
                      );
                    } finally {
                      setBusyId(null);
                    }
                  }}
                >
                  {busyId === b.id ? 'Updating...' : 'Update Ticket'}
                </button>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
