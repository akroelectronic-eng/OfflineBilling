AKRO OFFLINE BILLING - Version 1.1

ප්‍රධාන පහසුකම්
- KG, Grams, Liter සහ PCS භාණ්ඩ
- Offline billing සහ bill history
- Shop / Boutique නම, ලිපිනය සහ දුරකථන අංකය
- Cashier name සහ unique cashier ID
- Print කිරීමට පෙර 58mm receipt preview
- Bluetooth 58mm ESC/POS printer support
- Receipt එකේ shop header, cashier details සහ Thank you / Welcome again footer
- Shop, cashier සහ printer settings phone එකේ save වේ.

GitHub APK build:
1. ZIP එක extract කරන්න.
2. Extract කළ project එකේ ඇතුළත files සහ folders repository main branch එකට upload කරන්න.
3. Commit changes කරන්න.
4. Actions > Build Android APK workflow එක Success වන තුරු ඉන්න.
5. OfflineBilling-APK artifact එක download කර extract කරන්න.
6. app-debug.apk install කරන්න.

වැදගත්:
- Android Bluetooth settings තුළ 58mm printer එක pair කළ පසු App Settings තුළ Select paired printer කරන්න.
- Settings තුළ Shop details සහ Cashier name / ID පුරවා Save කරන්න.
- Billing screen එකේ Preview Bill බලලා Confirm & Print තෝරන්න.
- පරණ APK එකට වඩා අලුත් CI build එකේ signing certificate වෙනස් නම් update install කිරීම වෙනුවට පැරණි app එක uninstall කර අලුත් එක install කරන්න. Uninstall කළොත් phone එකේ local bill data මැකිය හැක.
