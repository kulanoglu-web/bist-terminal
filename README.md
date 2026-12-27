# BIST Terminal Native 13.4
Kotlin / Android Views; no embedded HTML, JavaScript, Capacitor or WebView.
Original data branch remains authoritative for scan, history, agent, macro, news and KAP data. Yahoo chart endpoints with GitHub fallback, cached successful data, automatic refresh. Android controls background scheduling. Intraday scans the 40 most liquid tickers; old Ziraat report marked 7 October 2026 archive.
Native 13.4 expands the daily and intraday radar, indicators, model explanations, charts with MA/volume/RSI, portfolio risk and virtual agent copy. Tests compare numerical output to the supplied original v13 JavaScript on deterministic fixtures. No broker connection, no real orders. Package com.bistterminal.nativeapp.verified installs alongside both earlier native and original versions because earlier build certificates differed; old installations and holdings stay intact. Backup JSON is supported for migration. Historical backtests report relative return with current-universe and fitted-model bias; no investment advice. Some old UI interactions and provider-only data are not yet fully reproduced.

13.4: The workflow packages validated real scan/daily/context JSON from the existing data branch, provides immediate offline content with timestamps, and tests the actual Android 13/14 UI offline before publishing the verified APK. Network refresh uses GitHub and CDN fallback. Historical prices are archive values, not live quotes.

### Native 13.4
Persistent bottom navigation, light/dark palette, ticker/company autocomplete, and manual refresh with offline fallback. GitHub CI tests the native candidate on Android 13 and 14; the distributed APK is signed separately with the private release key.
