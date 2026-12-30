# KiranaBill

**Smart Digital Counter for Kirana & General Stores**

KiranaBill turns your Android phone into a fast, easy-to-use digital billing counter. Scan packaged items with your camera, calculate loose items by weight or rupee amount, collect UPI payments with an instant QR code, track customer credit (*Udhar*), share receipts on WhatsApp, and check your daily sales—all backed up safely to your Google account.

---

## Requirements

- Android **7.0 (API 24)** or newer
- Working camera (for barcode scanning; manual barcode entry is also available)
- Internet connection for Google Sign-In and cloud sync
- Optional: **WhatsApp** or **WhatsApp Business** (for sharing digital bills and reminders) and a **UPI app** (for testing your ₹1 UPI QR setup)

---

## Getting Started (Step-by-Step)

### 1. Sign in with Google
Open **KiranaBill** and tap **Sign in with Google**. Your shop profile, products, bills, and Udhar ledger are tied securely to your Google account and stay synced across devices.

### 2. Set up your Shop Profile
Go to the **Shop** tab and fill in:
- **Shop name**, **phone number**, and **address**
- **GST number** (optional)
- **Bill prefix** and **receipt footer** message
- **UPI ID** (for generating payment QR codes on checkout and receipts)
- **Theme preference** (*System*, *Light*, or *Dark*)

Tap **Test ₹1 UPI Payment QR** before regular billing to confirm payments land in the right bank account.

### 3. Add your Products
Go to the **Items** tab:
- Tap the **+** button to add a product with its **name**, **category**, **selling price**, **unit** (*Pack* or *Kg*), **stock quantity**, and **low-stock alert threshold**.
- Use the **barcode scanner button** inside the editor to link a packet's barcode quickly.
- Just getting started? Tap **Load 24 Kirana Essentials** to add common starter items in one tap, then adjust their prices and stock to match your shop.

---

## Key Features

### Fast Billing (`Bill` tab)
- Search products by name or filter by **All**, **Favorites**, **Pack**, or **Kg (Loose)**.
- Tap the **Scan barcode** button to scan packaged products using your phone camera (includes torch toggle and manual barcode fallback).
- **Loose-item billing**: Tap any *Kg* item to bill either **By Weight** (e.g., `0.25 kg`, `0.5 kg`, `1 kg`) or **By ₹ Amount** (automatically calculates the matching weight).
- Open the floating cart bar to apply a discount, enter optional customer details, and complete checkout with **Cash**, **UPI**, or **Udhar**.
  - **Cash**: Enter cash received to see the exact change (or shortfall warning).
  - **UPI**: Displays a live scannable payment QR code for the exact bill total.
  - **Udhar**: Adds the bill directly to the customer's credit ledger.

### Digital Receipts & WhatsApp Sharing
After checkout (or from any bill in **Reports**), you can:
- **Share on WhatsApp** as a neatly formatted text receipt
- **Share / Print Receipt** as a crisp PNG image (suitable for messaging or printing)
- **Void a bill** if a mistake was made—stock is automatically restored, and Udhar bills automatically reverse the customer's balance with a matching ledger entry

### Udhar (Customer Credit) Ledger (`Udhar` tab)
- Add customers and track their live pending balance.
- Record **Credit given** or **Payment received** (Cash or UPI) at any time.
- Open a customer's ledger to review full transaction history.
- Send polite **WhatsApp payment reminders** directly to customers.

### Sales Reports & Backups (`Reports` tab)
- View total sales and payment breakdowns across **Today**, **Yesterday**, **Week**, **Month**, and **All**.
- Check **Cash**, **UPI**, and **Udhar** totals along with your **top-selling items** (with quantity and revenue).
- Browse full bill history and reopen any receipt.
- Export your records anytime:
  - **Export Bills CSV** — for spreadsheets and bookkeeping
  - **Backup Data (JSON)** — complete backup including bills, line items, and Udhar entries

---

## Permissions Used

| Permission | Purpose |
| :--- | :--- |
| **Internet & Network State** | Google Sign-In and real-time cloud backup/sync |
| **Camera** | Scanning product barcodes (optional; manual entry works without it) |
| **Vibrate** | Haptic feedback when a barcode is scanned |

---

## Best Practices & Safety Tips

- **Test UPI first:** Always verify your UPI setup with a **₹1 test payment** before billing customers.
- **Customer privacy:** Only send digital bills or Udhar reminders to customers who have shared their phone number with you.
- **Back up regularly:** Use **Export Bills CSV** or **Backup Data (JSON)** from the **Reports** tab periodically for an offline copy of your shop records.
- **Keep prices & stock updated:** Use the **Low Stock** filter in the **Items** tab to spot items that need restocking before busy hours.

---

## Owner Admin Panel (v1.1+)

When signed in with the verified owner Google account, **Shop → Owner Admin Panel** displays live total signups, active shops (today and last 7 days), total bills, cumulative sales, product/Udhar counts, CSV user export, and a read-only store inspector for any registered user. Regular users cannot see or access this panel.

---

## Installing the App

Download or export the APK from your AI Studio project (`Settings / Export` menu, or from the exported project ZIP) and install it on an Android 7.0+ phone. When installing outside a store, Android may ask you to allow installation from your browser or file manager.

For publishing to Google Play Console, see [`PLAY_STORE_LAUNCH.md`](PLAY_STORE_LAUNCH.md).

---

## Troubleshooting

- **Google Sign-In doesn't complete:** Make sure your device has an active internet connection and at least one Google account signed in under Android Settings.
- **Camera scanner won't open:** Grant the Camera permission in **Android Settings → Apps → KiranaBill → Permissions**, or enter the barcode manually.
- **UPI QR isn't accepted by an app:** Double-check your UPI ID in the **Shop** tab and run the **₹1 test payment**.
- **WhatsApp button doesn't open:** Confirm **WhatsApp** or **WhatsApp Business** is installed and the customer's 10-digit Indian mobile number is valid.

---

*Built with Material 3 • All rupee amounts use standard Indian numbering (e.g., ₹1,23,456.78).*
