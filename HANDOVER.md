# HANDOVER PROYEK: iyonzkasir v2.0

- **Repo GitHub:** `Mrunited22/Kasirkubaru` (`main`)
- **Dev Environment:** GitHub Codespaces + GitHub Actions CI (tanpa `gradlew` di repo; build lewat CI)
- **Firebase Project:** `iyonzkasirv2` (Spark Plan)
- **Web Menu Live:** `https://iyonzkasirv2.web.app`

## Sudah Selesai
- [x] Core v2.0, Room DB (20 Entity), Auth 2 Lapis, POS, Bundling, Dapur, Kasbon/Poin/Voucher, Multi-Cabang, Thermal Printer, Barcode Scanner, Encrypted Backup `.iyonz`
- [x] `firestore.rules`, `app/google-services.json` (`iyonzkasirv2`), `web/index.html` v2 deployed
- [x] UI/UX Gelombang 1 & 2 SELESAI 100%: Tema Putih Tulang & Abu Hangat (`Theme.kt` `#F7F6F2` + `CleanCard` + `CleanFilterPill` + `.tabular()`) seragam di seluruh layar (`MainActivity`, `Auth`, `Home`, `POS`, `Checkout`, `OrderSuccess`, `ActivityHub`, `Kitchen`, `OrdersHistory`, `KasbonAndCrm`, `WebOrders`, `ManageHub`, `CatalogManage`, `BundleManage`, `Expense`, `Report`, `Shift`, `Team`, `WebStore`, `SettingsAndBackup`, `AuditLog`)
- [x] Fix bug: Lockout PIN (`StaffPinScreen`), status dapur Open Bill (`PosV2State`), UI tukar poin (`PosCheckoutScreen`), label `"Delivery"` (`Access.kt`), filter cabang di tab Stok (`CatalogManageV2Screen`)
- [x] Optimasi Performa: `AppSound.kt` background executor, `MenuPhotoBox` Coil cache & resize, `PosV2Screen` `LocalConfiguration` + `contentType`, fast `NavHost` transitions
- [x] Branding Logo Baru `iyonz`: Adaptive Icon (`drawable-v26/ic_launcher.xml` + fallback `drawable/ic_launcher.xml`), `AuthEntryScreen.kt`, `web/index.html` SVG

## Sisa Tugas Berikutnya
1. [ ] **Fitur Warung Sembako (Langkah 1-3):**
   - Langkah 1: Pasang `BarcodeLookupHelper.kt` & `SembakoPresetData.kt` (belum masuk repo)
   - Langkah 2: UI `SembakoPresetDialog` di `CatalogManageV2Screen.kt` + Auto-Lookup Barcode di `CatalogDialogs.kt` + **"Tambah Cepat"** saat scan barcode di `PosV2Screen.kt`
   - Langkah 3: Scan Foto Kertas/Nota & Teks/Dikte Suara AI (`NoteImportHelper.kt` + `NoteImportScreen.kt` dengan Review Draft, Auto-Margin & Pembulatan Rp 500 + input Gemini API Key lokal di `SettingsAndBackupV2Screen.kt`)
2. [ ] **Langkah 7C:** Build APK Release di GitHub Actions & tes end-to-end di HP
