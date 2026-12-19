# AquaPure – 2m40s Side-by-Side Assessment Demo Plan

**Target Runtime**: 2:40 (strictly under 3:00 maximum)  
**Recommended Layout**: Side-by-side screen capture — **Android Emulator / Device (Left 45%)** and **React Admin Panel + n8n Browser Tabs (Right 55%)**

---

## Shot-by-Shot Walkthrough

| Time | Duration | Feature Demonstrated | Screen & Action |
| :--- | :--- | :--- | :--- |
| **0:00 – 0:12** | 12s | **Branding & Google Sign-In** | Launch **AquaPure** Android app -> show custom blue droplet adaptive icon & dark/light theme -> tap **Continue with Google** via Credential Manager -> land on Home screen. |
| **0:12 – 0:28** | 16s | **Home & 56-Product Catalog** | Scroll AquaPure banner, 8 category chips, Featured & Best Sellers -> open **Catalog** -> filter categories (*Water Purifiers*, *RO Membranes*, *Spare Parts*) -> search "Alkaline". |
| **0:28 – 0:44** | 16s | **Product Detail, Zoom & Cart** | Tap *AquaPure Glacier RO+UV+UF Pro 12L* -> pinch-to-zoom lightbox -> adjust quantity -> tap **Add to Cart** -> open **Cart** and show subtotal/total calculation. |
| **0:44 – 1:06** | 22s | **OSM Map Picker & Razorpay Checkout** | Tap **Checkout** -> open **OpenStreetMap Location Picker** -> tap pin on map + show Nominatim reverse-geocoded address -> select **Razorpay Test Mode** -> place order -> show `AQP-YYYYMMDD-XXXX` Order Confirmation + local notification. |
| **1:06 – 1:26** | 20s | **Real-Time Admin Panel Sync** | Point to **Admin Panel (Right)** -> show newly placed Android order appearing live in **Orders** without refreshing -> open order details -> click **Accept / CONFIRMED** -> show Android **Orders** & **Inbox** updating instantaneously. |
| **1:26 – 1:48** | 22s | **B2B Dealer Module & RBAC Isolation** | In Android **Dealer** tab -> show customer cannot see wholesale prices -> submit Dealer application (GSTIN + business info) -> switch to Admin **Dealers** -> click **Approve Dealer** -> Android Dealer portal immediately unlocks lower wholesale prices & bulk tier cart! |
| **1:48 – 2:06** | 18s | **Service Desk & Profile** | In Android **Services** tab -> book *RO Annual Maintenance* -> switch to Admin **Service Desk** -> assign technician & set status `ASSIGNED` -> show updated ticket + **Profile** dark mode toggle & Referral Code. |
| **2:06 – 2:28** | 22s | **Admin Catalog CRUD & Analytics** | Show Admin **Dashboard** KPIs & Recharts charts -> open **Products**, edit stock/price of a purifier and demonstrate real-time sync back to Android catalog. |
| **2:28 – 2:40** | 12s | **n8n AI Instagram & WAHA Workflow** | Switch to n8n tab showing imported `AquaPure Daily AI Instagram & WhatsApp Status Automation` -> highlight Google Sheets duplicate guard, Gemini caption node, Hugging Face image gen, Meta Instagram Graph publish, and optional WAHA branch. |
