import React, { useMemo, useState } from 'react';
import { Edit3, Plus, Search, Trash2, Upload, X } from 'lucide-react';
import {
  IMAGE_KEYS,
  PRODUCT_CATEGORIES,
  type DealerProduct,
  type Product,
  type ProductCategory,
} from '../types';
import { uploadProductImage } from '../services/firestoreService';

interface Props {
  products: Product[];
  dealerProducts: Record<string, DealerProduct>;
  onSave: (
    product: Omit<Product, 'createdAt' | 'updatedAt'>,
    wholesale: {
      wholesalePrice: number;
      minBulkQty: number;
      bulkTierQty: number;
      bulkTierDiscountPercent: number;
    },
    isNew: boolean
  ) => Promise<void>;
  onDelete: (productId: string) => Promise<void>;
  onNotify: (msg: string) => void;
}

interface FormState {
  id: string;
  name: string;
  sku: string;
  category: ProductCategory;
  customerPrice: string;
  wholesalePrice: string;
  minBulkQty: string;
  bulkTierQty: string;
  bulkTierDiscountPercent: string;
  stockQuantity: string;
  stages: string;
  capacity: string;
  warrantyMonths: string;
  imageKey: string;
  imageUrl: string;
  description: string;
  featured: boolean;
  bestSeller: boolean;
  recentlyAdded: boolean;
  recommended: boolean;
  rating: number;
  reviewCount: number;
}

const emptyForm = (): FormState => ({
  id: `aqp_custom_${Date.now()}`,
  name: '',
  sku: `AQP-${Math.floor(1000 + Math.random() * 9000)}`,
  category: 'Water Purifiers',
  customerPrice: '9999',
  wholesalePrice: '6999',
  minBulkQty: '5',
  bulkTierQty: '15',
  bulkTierDiscountPercent: '8',
  stockQuantity: '25',
  stages: '7-Stage RO + UV + Mineral',
  capacity: '10L Tank',
  warrantyMonths: '12',
  imageKey: 'ic_prod_ro_wall',
  imageUrl: '',
  description: '',
  featured: false,
  bestSeller: false,
  recentlyAdded: true,
  recommended: false,
  rating: 4.5,
  reviewCount: 0,
});

export const ProductsPage: React.FC<Props> = ({
  products,
  dealerProducts,
  onSave,
  onDelete,
  onNotify,
}) => {
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<string>('ALL');
  const [stockFilter, setStockFilter] = useState<'ALL' | 'LOW_STOCK' | 'OUT_OF_STOCK'>('ALL');
  const [editingIsNew, setEditingIsNew] = useState(false);
  const [form, setForm] = useState<FormState | null>(null);
  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);

  const categoryCounts = useMemo(() => {
    const counts: Record<string, number> = {};
    for (const p of products) {
      counts[p.category] = (counts[p.category] || 0) + 1;
    }
    return counts;
  }, [products]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return products.filter((p) => {
      const catOk = categoryFilter === 'ALL' || p.category === categoryFilter;
      const stockOk =
        stockFilter === 'ALL' ||
        (stockFilter === 'OUT_OF_STOCK' && p.stockQuantity <= 0) ||
        (stockFilter === 'LOW_STOCK' && p.stockQuantity > 0 && p.stockQuantity <= 10);
      const qOk =
        !q ||
        p.name.toLowerCase().includes(q) ||
        p.sku.toLowerCase().includes(q) ||
        p.category.toLowerCase().includes(q);
      return catOk && stockOk && qOk;
    });
  }, [products, search, categoryFilter, stockFilter]);

  const openCreate = () => {
    setEditingIsNew(true);
    setForm(emptyForm());
  };

  const openEdit = (p: Product) => {
    const dp = dealerProducts[p.id];
    setEditingIsNew(false);
    setForm({
      id: p.id,
      name: p.name,
      sku: p.sku,
      category: p.category,
      customerPrice: String(p.customerPrice),
      wholesalePrice: String(dp?.wholesalePrice ?? Math.round(p.customerPrice * 0.7)),
      minBulkQty: String(dp?.minBulkQty ?? 5),
      bulkTierQty: String(dp?.bulkTierQty ?? 15),
      bulkTierDiscountPercent: String(dp?.bulkTierDiscountPercent ?? 8),
      stockQuantity: String(p.stockQuantity),
      stages: p.stages,
      capacity: p.capacity,
      warrantyMonths: String(p.warrantyMonths),
      imageKey: p.imageKey,
      imageUrl: p.imageUrl || '',
      description: p.description,
      featured: p.featured,
      bestSeller: p.bestSeller,
      recentlyAdded: p.recentlyAdded,
      recommended: p.recommended,
      rating: p.rating,
      reviewCount: p.reviewCount,
    });
  };

  const handleUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file || !form) return;
    setUploading(true);
    try {
      const url = await uploadProductImage(file);
      setForm({ ...form, imageUrl: url });
      onNotify('Image uploaded and attached to product.');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Upload failed');
    } finally {
      setUploading(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!form) return;
    const trimmedName = form.name.trim();
    const trimmedSku = form.sku.trim();
    const trimmedDesc = form.description.trim();
    const customerPrice = Number(form.customerPrice);
    const wholesalePrice = Number(form.wholesalePrice);
    const stock = Math.round(Number(form.stockQuantity));
    const minBulkQty = Math.round(Number(form.minBulkQty));
    const bulkTierQty = Math.round(Number(form.bulkTierQty));
    const bulkTierDiscountPercent = Number(form.bulkTierDiscountPercent);
    const warrantyMonths = Math.round(Number(form.warrantyMonths));

    if (trimmedName.length < 2 || trimmedName.length > 140) {
      onNotify('Product name must be between 2 and 140 characters.');
      return;
    }
    if (trimmedSku.length < 3 || trimmedSku.length > 40) {
      onNotify('SKU must be between 3 and 40 characters.');
      return;
    }
    if (trimmedDesc.length < 5 || trimmedDesc.length > 2000) {
      onNotify('Description must be between 5 and 2000 characters.');
      return;
    }
    if (!Number.isFinite(customerPrice) || customerPrice <= 0 || customerPrice > 1000000) {
      onNotify('Customer price must be between ₹1 and ₹10,00,000.');
      return;
    }
    if (!Number.isFinite(wholesalePrice) || wholesalePrice <= 0 || wholesalePrice >= customerPrice) {
      onNotify('Wholesale price must be greater than ₹0 and lower than customer price.');
      return;
    }
    if (!Number.isFinite(stock) || stock < 0 || stock > 100000) {
      onNotify('Stock quantity must be between 0 and 100,000.');
      return;
    }
    if (!Number.isFinite(minBulkQty) || minBulkQty < 1 || minBulkQty > 500) {
      onNotify('Min bulk qty must be between 1 and 500.');
      return;
    }
    if (!Number.isFinite(bulkTierQty) || bulkTierQty < minBulkQty || bulkTierQty > 1000) {
      onNotify('Bulk tier qty must be at least min bulk qty and at most 1,000.');
      return;
    }
    if (!Number.isFinite(bulkTierDiscountPercent) || bulkTierDiscountPercent < 0 || bulkTierDiscountPercent > 50) {
      onNotify('Bulk tier discount must be between 0% and 50%.');
      return;
    }
    if (!Number.isFinite(warrantyMonths) || warrantyMonths < 0 || warrantyMonths > 120) {
      onNotify('Warranty months must be between 0 and 120.');
      return;
    }

    setSaving(true);
    try {
      await onSave(
        {
          id: form.id,
          name: trimmedName,
          sku: trimmedSku,
          category: form.category,
          customerPrice,
          stockQuantity: stock,
          rating: form.rating,
          reviewCount: form.reviewCount,
          available: stock > 0,
          imageKey: form.imageKey,
          imageUrl: form.imageUrl.trim() || undefined,
          stages: form.stages,
          capacity: form.capacity,
          warrantyMonths,
          description: trimmedDesc,
          featured: form.featured,
          bestSeller: form.bestSeller,
          recentlyAdded: form.recentlyAdded,
          recommended: form.recommended,
        },
        {
          wholesalePrice,
          minBulkQty,
          bulkTierQty,
          bulkTierDiscountPercent,
        },
        editingIsNew
      );
      setForm(null);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to save product.');
    } finally {
      setSaving(false);
    }
  };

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
          <h2 style={{ margin: 0 }}>Product & Wholesale Catalog</h2>
          <p style={{ margin: '4px 0 0', color: 'var(--aq-muted)', fontSize: 13.5 }}>
            {products.length} products • Customer & B2B dealer pricing stored separately
          </p>
        </div>
        <button className="btn btn-primary" onClick={openCreate}>
          <Plus size={16} /> Add Product
        </button>
      </div>

      <div className="card" style={{ marginBottom: 16 }}>
        <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
          <div style={{ position: 'relative', flex: '1 1 260px' }}>
            <Search
              size={16}
              style={{ position: 'absolute', left: 12, top: 12, color: 'var(--aq-muted)' }}
            />
            <input
              className="input"
              style={{ paddingLeft: 36 }}
              placeholder="Search name, SKU, category..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
          <select
            className="select"
            style={{ width: 220 }}
            value={categoryFilter}
            onChange={(e) => setCategoryFilter(e.target.value)}
          >
            <option value="ALL">All Categories ({products.length})</option>
            {PRODUCT_CATEGORIES.map((cat) => (
              <option key={cat} value={cat}>
                {cat} ({categoryCounts[cat] || 0})
              </option>
            ))}
          </select>
          <select
            className="select"
            style={{ width: 190 }}
            value={stockFilter}
            onChange={(e) =>
              setStockFilter(e.target.value as 'ALL' | 'LOW_STOCK' | 'OUT_OF_STOCK')
            }
          >
            <option value="ALL">All Stock Levels</option>
            <option value="LOW_STOCK">Low Stock (1–10)</option>
            <option value="OUT_OF_STOCK">Out of Stock (0)</option>
          </select>
        </div>
      </div>

      <div className="card">
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Product</th>
                <th>Category</th>
                <th>Customer ₹</th>
                <th>Wholesale ₹</th>
                <th>Stock</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((p) => {
                const dp = dealerProducts[p.id];
                return (
                  <tr key={p.id}>
                    <td>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                        {p.imageUrl ? (
                          <img
                            src={p.imageUrl}
                            alt={p.name}
                            style={{ width: 38, height: 38, borderRadius: 8, objectFit: 'cover' }}
                          />
                        ) : (
                          <div
                            style={{
                              width: 38,
                              height: 38,
                              borderRadius: 8,
                              background: 'var(--aq-primary-soft)',
                              color: 'var(--aq-primary)',
                              display: 'grid',
                              placeItems: 'center',
                              fontWeight: 700,
                              fontSize: 12,
                            }}
                          >
                            AQ
                          </div>
                        )}
                        <div>
                          <div style={{ fontWeight: 600 }}>{p.name}</div>
                          <div className="mono" style={{ fontSize: 11.5, color: 'var(--aq-muted)' }}>
                            {p.sku} • {p.stages}
                          </div>
                        </div>
                      </div>
                    </td>
                    <td>
                      <span className="pill pill-blue">{p.category}</span>
                    </td>
                    <td style={{ fontWeight: 600 }}>₹{p.customerPrice.toLocaleString('en-IN')}</td>
                    <td style={{ fontWeight: 600, color: 'var(--aq-success)' }}>
                      {dp ? (
                        <div>
                          <div>₹{dp.wholesalePrice.toLocaleString('en-IN')}</div>
                          <div style={{ fontSize: 11, color: 'var(--aq-muted)', fontWeight: 500 }}>
                            MOQ {dp.minBulkQty} • {dp.bulkTierDiscountPercent}% off @ {dp.bulkTierQty}+
                          </div>
                        </div>
                      ) : (
                        '—'
                      )}
                    </td>
                    <td>
                      <span
                        className={`pill ${
                          p.stockQuantity > 10
                            ? 'pill-green'
                            : p.stockQuantity > 0
                              ? 'pill-amber'
                              : 'pill-red'
                        }`}
                      >
                        {p.stockQuantity} units
                      </span>
                    </td>
                    <td>
                      <div style={{ display: 'flex', gap: 6 }}>
                        <button className="btn btn-outline btn-sm" onClick={() => openEdit(p)}>
                          <Edit3 size={14} /> Edit
                        </button>
                        <button
                          className="btn btn-danger btn-sm"
                          onClick={async () => {
                            if (window.confirm(`Delete ${p.name}?`)) {
                              try {
                                await onDelete(p.id);
                              } catch (err) {
                                onNotify(
                                  err instanceof Error ? err.message : 'Failed to delete product.'
                                );
                              }
                            }
                          }}
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      {form && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
              <h3 style={{ margin: 0 }}>{editingIsNew ? 'Add New Product' : `Edit ${form.sku}`}</h3>
              <button className="btn btn-outline btn-sm" onClick={() => setForm(null)}>
                <X size={16} />
              </button>
            </div>
            <form onSubmit={handleSubmit}>
              <div className="form-grid">
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Product Name *</label>
                  <input
                    className="input"
                    required
                    value={form.name}
                    onChange={(e) => setForm({ ...form, name: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>SKU *</label>
                  <input
                    className="input"
                    required
                    value={form.sku}
                    onChange={(e) => setForm({ ...form, sku: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Category</label>
                  <select
                    className="select"
                    value={form.category}
                    onChange={(e) => setForm({ ...form, category: e.target.value as ProductCategory })}
                  >
                    {PRODUCT_CATEGORIES.map((c) => (
                      <option key={c} value={c}>
                        {c}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Stock Quantity</label>
                  <input
                    className="input"
                    type="number"
                    min={0}
                    required
                    value={form.stockQuantity}
                    onChange={(e) => setForm({ ...form, stockQuantity: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Customer Price (₹) *</label>
                  <input
                    className="input"
                    type="number"
                    min={1}
                    required
                    value={form.customerPrice}
                    onChange={(e) => setForm({ ...form, customerPrice: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Dealer Wholesale Price (₹) *</label>
                  <input
                    className="input"
                    type="number"
                    min={1}
                    required
                    value={form.wholesalePrice}
                    onChange={(e) => setForm({ ...form, wholesalePrice: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Min Bulk Qty</label>
                  <input
                    className="input"
                    type="number"
                    min={1}
                    value={form.minBulkQty}
                    onChange={(e) => setForm({ ...form, minBulkQty: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Bulk Tier Qty & Extra % Off</label>
                  <div style={{ display: 'flex', gap: 6 }}>
                    <input
                      className="input"
                      type="number"
                      min={1}
                      value={form.bulkTierQty}
                      onChange={(e) => setForm({ ...form, bulkTierQty: e.target.value })}
                    />
                    <input
                      className="input"
                      type="number"
                      min={0}
                      max={50}
                      value={form.bulkTierDiscountPercent}
                      onChange={(e) => setForm({ ...form, bulkTierDiscountPercent: e.target.value })}
                    />
                  </div>
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Purification / Spec</label>
                  <input
                    className="input"
                    value={form.stages}
                    onChange={(e) => setForm({ ...form, stages: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Capacity / Size</label>
                  <input
                    className="input"
                    value={form.capacity}
                    onChange={(e) => setForm({ ...form, capacity: e.target.value })}
                  />
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Artwork Key (Fallback)</label>
                  <select
                    className="select"
                    value={form.imageKey}
                    onChange={(e) => setForm({ ...form, imageKey: e.target.value })}
                  >
                    {IMAGE_KEYS.map((k) => (
                      <option key={k} value={k}>
                        {k}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label style={{ fontSize: 12, fontWeight: 600 }}>Product Image URL (or Upload)</label>
                  <div style={{ display: 'flex', gap: 6 }}>
                    <input
                      className="input"
                      placeholder="https://..."
                      value={form.imageUrl}
                      onChange={(e) => setForm({ ...form, imageUrl: e.target.value })}
                    />
                    <label className="btn btn-outline btn-sm" style={{ cursor: 'pointer' }}>
                      <Upload size={14} />
                      {uploading ? '...' : 'File'}
                      <input type="file" accept="image/*" hidden onChange={handleUpload} />
                    </label>
                  </div>
                </div>
              </div>

              <div style={{ marginTop: 12 }}>
                <label style={{ fontSize: 12, fontWeight: 600 }}>Description *</label>
                <textarea
                  className="textarea"
                  rows={3}
                  required
                  value={form.description}
                  onChange={(e) => setForm({ ...form, description: e.target.value })}
                />
              </div>

              <div style={{ display: 'flex', gap: 16, flexWrap: 'wrap', margin: '12px 0' }}>
                {(
                  [
                    ['featured', 'Featured'],
                    ['bestSeller', 'Best Seller'],
                    ['recentlyAdded', 'Recently Added'],
                    ['recommended', 'Recommended'],
                  ] as const
                ).map(([key, label]) => (
                  <label key={key} style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 13 }}>
                    <input
                      type="checkbox"
                      checked={form[key]}
                      onChange={(e) => setForm({ ...form, [key]: e.target.checked })}
                    />
                    {label}
                  </label>
                ))}
              </div>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
                <button type="button" className="btn btn-outline" onClick={() => setForm(null)}>
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={saving}>
                  {saving ? 'Saving...' : 'Save Product'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
