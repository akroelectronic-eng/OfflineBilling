OFFLINE BILLING - UPDATED SOURCE PROJECT

Features:
- English user interface
- Offline billing and local Room database
- Item price setup per KG or Liter
- For KG items, enter quantity in grams (g) or kilograms (KG)
- For liquid items, enter quantity in liters
- Automatic line total calculation
- Bluetooth 58mm receipt printing and bill history

Price rules:
- Set the item price as the price for 1 KG or 1 Liter.
- Example: price per KG = 1000. Enter 250 and select g; total = 250.00.
- Example: price per Liter = 500. Enter 0.5; total = 250.00.

Open this folder in Android Studio and build the APK using Build > Build Bundle(s) / APK(s) > Build APK(s).
The first build may require internet to download Gradle dependencies. Normal app use does not require internet.
Existing version 1 databases are upgraded automatically; old items are treated as KG items.
Pair the Bluetooth printer in Android Bluetooth settings before selecting it in the app.
