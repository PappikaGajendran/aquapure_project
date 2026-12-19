import React, { useState } from 'react';
import { Check, XCircle } from 'lucide-react';
import type { DealerAccount, DealerStatus } from '../types';

interface Props {
  dealers: DealerAccount[];
  onNotify: (msg: string) => void;
  onUpdateDealer: (
    dealer: DealerAccount,
    status: DealerStatus,
    adminNotes: string
  ) => Promise<void>;
}

export const DealersPage: React.FC<Props> = ({ dealers, onNotify, onUpdateDealer }) => {
  const [filter, setFilter] = useState<'ALL' | DealerStatus>('ALL');
  const [notesMap, setNotesMap] = useState<Record<string, string>>({});
  const [busyId, setBusyId] = useState<string | null>(null);

  const filtered = dealers.filter((d) => filter === 'ALL' || d.status === filter);

  return (
    <div>
      <div style={{ marginBottom: 16 }}>
        <h2 style={{ margin: 0 }}>B2B Dealer Applications & Accounts</h2>
        <p style={{ margin: '4px 0 0', color: 'var(--aq-muted)', fontSize: 13.5 }}>
          Approving a dealer immediately unlocks wholesale pricing and bulk tiers inside their Android app
        </p>
      </div>

      <div className="card" style={{ marginBottom: 16, display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        {(['ALL', 'PENDING', 'APPROVED', 'REJECTED'] as const).map((st) => (
          <button
            key={st}
            className={`btn btn-sm ${filter === st ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => setFilter(st)}
          >
            {st} ({st === 'ALL' ? dealers.length : dealers.filter((d) => d.status === st).length})
          </button>
        ))}
      </div>

      <div style={{ display: 'grid', gap: 14 }}>
        {filtered.length === 0 && (
          <div className="card" style={{ textAlign: 'center', color: 'var(--aq-muted)' }}>
            No dealer applications in this view.
          </div>
        )}
        {filtered.map((dealer) => {
          const noteVal = notesMap[dealer.id] ?? dealer.adminNotes ?? '';
          return (
            <div key={dealer.id} className="card">
              <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 10 }}>
                <div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                    <h3 style={{ margin: 0 }}>{dealer.businessName}</h3>
                    <span
                      className={`pill ${
                        dealer.status === 'APPROVED'
                          ? 'pill-green'
                          : dealer.status === 'REJECTED'
                            ? 'pill-red'
                            : 'pill-amber'
                      }`}
                    >
                      {dealer.status}
                    </span>
                  </div>
                  <div style={{ fontSize: 13, color: 'var(--aq-muted)', marginTop: 4 }}>
                    Owner: <strong>{dealer.ownerName}</strong> • {dealer.email} • {dealer.phone}
                  </div>
                  <div className="mono" style={{ fontSize: 12.5, marginTop: 4 }}>
                    GSTIN: {dealer.gstNumber} • {dealer.city}
                  </div>
                  <div style={{ fontSize: 13, marginTop: 4 }}>{dealer.address}</div>
                </div>
              </div>

              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', marginTop: 14, alignItems: 'center' }}>
                <input
                  className="input"
                  style={{ flex: '1 1 240px' }}
                  placeholder="Optional admin notes (credit limit, territory, reason)..."
                  value={noteVal}
                  onChange={(e) => setNotesMap({ ...notesMap, [dealer.id]: e.target.value })}
                />
                <button
                  className="btn btn-success btn-sm"
                  disabled={busyId === dealer.id || dealer.status === 'APPROVED'}
                  onClick={async () => {
                    setBusyId(dealer.id);
                    try {
                      await onUpdateDealer(dealer, 'APPROVED', noteVal);
                    } catch (err) {
                      onNotify(
                        err instanceof Error ? err.message : 'Failed to approve dealer.'
                      );
                    } finally {
                      setBusyId(null);
                    }
                  }}
                >
                  <Check size={14} /> Approve Dealer
                </button>
                <button
                  className="btn btn-danger btn-sm"
                  disabled={busyId === dealer.id || dealer.status === 'REJECTED'}
                  onClick={async () => {
                    setBusyId(dealer.id);
                    try {
                      await onUpdateDealer(dealer, 'REJECTED', noteVal);
                    } catch (err) {
                      onNotify(
                        err instanceof Error ? err.message : 'Failed to reject dealer.'
                      );
                    } finally {
                      setBusyId(null);
                    }
                  }}
                >
                  <XCircle size={14} /> Reject
                </button>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
