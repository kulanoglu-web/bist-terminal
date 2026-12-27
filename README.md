# BIST Terminal Native 13.1

Native Kotlin / Android Views, no embedded HTML, JavaScript, Capacitor or WebView.
The original main branch and data workflow remain authoritative for scan.json, historical d/T.json, context c/T.json, reports and simulated agent output.
The Android package remains com.bistterminal.nativeapp (installed separately from the original com.bist.terminal).
The native client shows delayed data, caches successful responses and requests periodic background refresh through Android JobScheduler. Android controls actual job timing. No broker connection or real orders. Old portfolio backup JSON (real/paper) can be imported from the original app's backup text; actual holdings inside another installation cannot be read automatically.
The historical ridge model test uses the same 27 feature formulas and weights as the v13 HTML source, with dates aligned and the latest bar excluded. Results are relative returns (not realized account performance), potentially biased by fitted model and selected universe. The native version does not yet reproduce every original intraday, research and portfolio risk feature.
