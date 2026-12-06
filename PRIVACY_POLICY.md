# Privacy Policy — QTax: SME Invoice & VAT Vault

**Last Updated:** December 6, 2026  
**Developer:** PM.Developer (`pm.androids@gmail.com`)  
**Website:** https://motza007.github.io

## 1. 100% On-Device Processing (Zero Cloud Uploads)
QTax processes every tax invoice photo, vendor name, 13-digit Tax ID, VAT 7% calculation, withholding tax (WHT) figure, and attached image strictly offline on your Android device using bundled AI models. **We do not upload, collect, transmit, or store any invoice images or financial/tax data on external servers.**

## 2. Permissions Used
- **Camera (`CAMERA`):** Used solely when you tap *Take Invoice Photo* to photograph a paper tax invoice or receipt.
- **Google Play Billing (`BILLING`, `INTERNET`, `ACCESS_NETWORK_STATE`):** Used solely to verify and restore your optional *QTax Pro* lifetime purchase through Google Play. No billing or personal identity data is shared with third-party analytics or ad trackers.
- **No Broad Storage Permission:** QTax uses Android's Photo Picker (`ACTION_PICK_IMAGES`) and Storage Access Framework (`MediaStore.Downloads`) — never requesting broad `READ_MEDIA_IMAGES` storage access.

## 3. Local Data Control
Saved invoices and downscaled attached images stay privately inside app-private storage (`filesDir/invoices/` and `SharedPreferences`) and are deleted immediately when you remove an item, clear the vault, or uninstall the app.

## 4. Contact
For privacy questions or support, email **pm.androids@gmail.com**.
